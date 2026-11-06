# 1. A modular monolith with hexagonal modules

Status: Accepted, 6 November 2026

## Context

Emporium covers four business capabilities: the catalogue, CSV imports, search and ordering with payment. The
team is small, the load is modest and every capability shares one database. The code still has to stay easy to
split later, because search and payments are the parts most likely to move to dedicated services.

## Decision

Build one deployable Spring Boot application, organised by feature: `catalog`, `imports`, `search`, `ordering`,
`payments`, `security` and a small `shared` kernel. Inside a module the code follows ports and adapters:

- `domain` holds records, value objects and repository interfaces, with no Spring, JDBC or HTTP types;
- `application` holds the use cases and owns transactions;
- `infrastructure` implements the ports with JDBC;
- `web` holds controllers and request and response types;
- `api` is the only package another module may use.

ArchUnit tests enforce these rules on every build: modules depend on each other only through `api`, there are no
cycles, the shared kernel depends on no feature, domain code is framework-free and only infrastructure touches the
database.

## Alternatives considered

- **Layered packages** (`controller`, `service`, `repository`): familiar, but every feature is spread over the whole
  tree and nothing stops cross-feature coupling.
- **Microservices**: independent deployment and scaling, at the cost of distributed transactions for checkout,
  more infrastructure and slower local development. Not justified at this size.
- **Spring Modulith**: a good fit for the same idea; plain ArchUnit rules were enough here and keep the rules
  visible in one test class.

## Consequences

A module can be extracted by replacing its `api` calls with a network client. The rules cost a few lines of test
code and some discipline in naming packages.
