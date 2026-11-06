.PHONY: up down clean logs test backend-test frontend-test smoke e2e

up:
	docker compose up --build -d --wait
	@echo "Emporium is running at http://localhost:$${APP_PORT:-8080}"

down:
	docker compose down

clean:
	docker compose down -v

logs:
	docker compose logs -f app

test: backend-test frontend-test

backend-test:
	cd backend && ./mvnw -B verify

frontend-test:
	cd frontend && npm ci && npm run lint && npm run typecheck && npm test

smoke:
	./scripts/smoke.sh

e2e:
	cd e2e && npm ci && npx playwright install chromium && npx playwright test
