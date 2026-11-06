# 9. One container image serves the API and the UI

Status: Accepted, 6 November 2026

## Context

The application must start from a clean clone with one command and behave the same on every machine.

## Decision

- A multi-stage `Dockerfile` builds the frontend with Node, copies the bundle into the Spring Boot application's
  static resources, builds the jar with the Maven wrapper and extracts it into layers.
- The runtime stage is a Java 25 JRE image running as a non-root user, with a health check on the readiness
  probe. The application serves the UI and the API on one port, which removes CORS entirely.
- `docker-compose.yml` adds PostgreSQL 17 with a named volume and a health check; the application starts when
  the database is healthy, and Flyway migrates the schema on start-up.
- Configuration comes from environment variables with working defaults; `.env.example` lists them.

## Alternatives considered

- **Separate frontend container behind nginx**: independent deployment and caching, at the cost of a second
  image, a proxy configuration and CORS or a reverse proxy rule. Worth it when the UI is served from a CDN.
- **Cloud Native Buildpacks** (`spring-boot:build-image`): no Dockerfile to maintain, but less explicit, and the
  frontend build still needs a separate step.
- **Native image**: faster start-up and lower memory, at the cost of much longer builds and reflection
  configuration.

## Consequences

One artefact to version and deploy. Static assets have content hashes and are cached for a year, while
`index.html` is never cached, so a deployment takes effect on the next page load.
