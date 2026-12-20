# Recruit Candidates

A Java service for managing candidate information: create, view, update, delete, search, and filter candidates on multiple criteria. Data is persisted in MySQL.

> **Status:** design phase. The DB design and the candidate API are agreed. The search API, the tech stack and the implementation come next. Sections marked _TBD_ will be filled in as the work progresses.

## Documentation

| Document | What it covers |
|---|---|
| [Candidates: DB design](docs/candidates/db-design.md) | Table diagram, columns, indexes, sample candidate row, read and write paths |
| [Candidates: API](docs/candidates/api.md) | Candidate, work experience and education endpoints; request and response models; filter format; pagination; errors |
| [Candidates: OpenAPI spec](docs/candidates/openapi.yaml) | Machine-readable API definition (OpenAPI 3.0) |
| [Product decisions](docs/product-decisions.md) | What the product does and doesn't do, and why |
| [Design decisions](docs/design-decisions.md) | Each technical decision with context, alternatives and tradeoffs |
| [Request flow](docs/request-flow.md) | Layers, request lifecycle, validation, error handling, logging |
| [Scaling](docs/scaling.md) | How the design evolves for many more users and records |
| [Testing](docs/testing.md) | Test strategy and how to run the tests |
| [AI usage](docs/ai-usage.md) | Where and how AI was used, and where its advice was not followed |

## Tech stack

- Java (version _TBD_)
- MySQL 5.7.30 (InnoDB, utf8mb4)
- Framework, build tool and libraries: _TBD_

## How to run

_TBD after implementation._ This section will cover:

- prerequisites
- starting MySQL with docker-compose
- build, run and test commands
- sample requests
