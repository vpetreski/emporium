# 7. Session cookies with CSRF protection for the browser

Status: Accepted, 6 November 2026

## Context

The only client is the bundled single-page application, served from the same origin as the API. Two roles exist:
administrators manage the catalogue and imports, customers buy and see their own orders. Browsing and search are
public.

## Decision

- Spring Security form login at `POST /api/v1/auth/login`, answering with JSON instead of redirects, and an
  HTTP-only, `SameSite=Lax` session cookie.
- CSRF protection stays on, using Spring Security's single-page application support: the token is published in
  an `XSRF-TOKEN` cookie and the client echoes it in the `X-XSRF-TOKEN` header on every state-changing request.
- Authorisation is declared per route: search, categories, single product reads and cart quotes are public;
  product administration and imports need `ADMIN`; checkout and orders need `CUSTOMER`, and a customer can only
  read their own orders.
- Two local users (`admin` and `customer`) are configured in memory, with passwords taken from the environment.
- Responses carry a strict Content-Security-Policy, `Referrer-Policy`, `Permissions-Policy` and
  `X-Frame-Options`, and unauthenticated or forbidden API calls get Problem Details JSON.

## Alternatives considered

- **JWT bearer tokens**: suited to third-party and mobile clients, but tokens stored by a browser are exposed to
  script and are hard to revoke. A same-origin browser app gains nothing from them.
- **OAuth 2.0 / OpenID Connect with an identity provider**: the right production answer for real customer
  accounts; it replaces the local user store without changing the authorisation rules.
- **No CSRF protection because the API is JSON**: unsafe, since a cookie-authenticated API can still receive
  cross-site form posts.

## Consequences

Sessions live in memory, so a second instance needs sticky sessions or a shared session store. Real accounts,
registration and password storage are out of scope and listed in the production next steps.
