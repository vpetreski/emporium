export function newIdempotencyKey(): string {
  return `checkout-${crypto.randomUUID()}`;
}

export function shortId(id: string): string {
  return id.slice(0, 8).toUpperCase();
}
