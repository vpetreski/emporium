#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
CSV_FILE="${CSV_FILE:-$(dirname "$0")/../samples/products.csv}"
WORK_DIR="$(mktemp -d)"
trap 'rm -rf "$WORK_DIR"' EXIT

step() { printf '\n== %s\n' "$1"; }
fail() { printf 'FAILED: %s\n' "$1" >&2; exit 1; }
expect() { [[ "$1" == "$2" ]] || fail "$3: expected '$2' but got '$1'"; }

xsrf() { awk '$6 == "XSRF-TOKEN" { token = $7 } END { print token }' "$1"; }

call() {
  local jar="$1" method="$2" path="$3"
  shift 3
  curl -sS -o "$WORK_DIR/body" -w '%{http_code}' -b "$jar" -c "$jar" -X "$method" \
    -H "X-XSRF-TOKEN: $(xsrf "$jar")" "$@" "$BASE_URL$path"
}

login() {
  local jar="$1" username="$2" password="$3"
  curl -sS -o /dev/null -b "$jar" -c "$jar" "$BASE_URL/api/v1/auth/session"
  expect "$(call "$jar" POST /api/v1/auth/login --data-urlencode "username=$username" \
    --data-urlencode "password=$password")" 200 "login as $username"
  curl -sS -o /dev/null -b "$jar" -c "$jar" "$BASE_URL/api/v1/auth/session"
}

body() { jq -r "$@" "$WORK_DIR/body"; }

stock_of() {
  curl -sS "$BASE_URL/api/v1/products/$1" | jq -r '.stock'
}

checkout_payload() {
  jq -n --arg product "$1" --arg card "$2" '{
    lines: [{ productId: $product, quantity: 1 }],
    card: { number: $card, expiryMonth: 12, expiryYear: 2030, cvc: "123", holderName: "Smoke Test" }
  }'
}

step "Waiting for $BASE_URL to become ready"
for _ in $(seq 1 60); do
  curl -fsS "$BASE_URL/actuator/health/readiness" >/dev/null 2>&1 && break
  sleep 2
done
curl -fsS "$BASE_URL/actuator/health/readiness" | jq -e '.status == "UP"' >/dev/null || fail "not ready"

step "Signing in as the administrator"
ADMIN="$WORK_DIR/admin.cookies"
login "$ADMIN" admin "${ADMIN_PASSWORD:-admin123}"

step "Validating $CSV_FILE (dry run)"
expect "$(call "$ADMIN" POST /api/v1/imports -F "file=@$CSV_FILE;type=text/csv")" 201 "upload"
JOB_ID="$(body .id)"
expect "$(body .status)" VALIDATED "import status"
expect "$(body '.counts | [.totalRows, .superseded, .rejected, .skipped, .warnings] | @csv')" \
  "97,3,5,2,7" "dry-run counts (rows, superseded, rejected, skipped, warnings)"
expect "$(body '.counts.create + .counts.update + .counts.unchanged')" 87 "rows that will be applied"
printf 'dry run: %s\n' "$(body -c .counts)"

step "Applying the import"
expect "$(call "$ADMIN" POST "/api/v1/imports/$JOB_ID/apply")" 200 "apply"
expect "$(body .status)" APPLIED "import status after apply"
printf 'applied: %s\n' "$(body -c .counts)"

step "Searching with a typo"
curl -sS -G "$BASE_URL/api/v1/search/products" --data-urlencode "q=blutooth speker" -o "$WORK_DIR/body"
expect "$(body '.items[0].name')" "Bluetooth Speaker" "first result for 'blutooth speker'"
printf 'found: %s\n' "$(body '[.items[].sku] | join(", ")')"

step "Signing in as the customer"
CUSTOMER="$WORK_DIR/customer.cookies"
login "$CUSTOMER" customer "${CUSTOMER_PASSWORD:-customer123}"
curl -sS -G "$BASE_URL/api/v1/search/products" --data-urlencode "q=RS-001" -o "$WORK_DIR/body"
PRODUCT_ID="$(body '.items[0].id')"
expect "$(body '.items[0].sku')" RS-001 "product lookup"
STOCK_BEFORE="$(stock_of "$PRODUCT_ID")"

step "Paying with the approving test card"
KEY="smoke-$(date +%s)-$RANDOM"
expect "$(call "$CUSTOMER" POST /api/v1/orders -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $KEY" -d "$(checkout_payload "$PRODUCT_ID" 4242424242424242)")" 201 "checkout"
ORDER_ID="$(body .id)"
expect "$(body .status)" PAID "order status"
expect "$(stock_of "$PRODUCT_ID")" "$((STOCK_BEFORE - 1))" "stock after a paid order"
printf 'order %s paid, stock %s -> %s\n' "$ORDER_ID" "$STOCK_BEFORE" "$((STOCK_BEFORE - 1))"

step "Paying with the declining test card"
expect "$(call "$CUSTOMER" POST /api/v1/orders -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $KEY-declined" -d "$(checkout_payload "$PRODUCT_ID" 4000000000000002)")" 402 "declined checkout"
expect "$(body .code)" PAYMENT_DECLINED "problem code"
expect "$(stock_of "$PRODUCT_ID")" "$((STOCK_BEFORE - 1))" "stock after a declined payment"

step "Replaying the first Idempotency-Key"
expect "$(call "$CUSTOMER" POST /api/v1/orders -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $KEY" -D "$WORK_DIR/headers" \
  -d "$(checkout_payload "$PRODUCT_ID" 4242424242424242)")" 201 "replayed checkout"
expect "$(body .id)" "$ORDER_ID" "replayed order id"
grep -qi '^Idempotent-Replayed: true' "$WORK_DIR/headers" || fail "missing Idempotent-Replayed header"
expect "$(stock_of "$PRODUCT_ID")" "$((STOCK_BEFORE - 1))" "stock after the replay"

printf '\nSmoke test passed.\n'
