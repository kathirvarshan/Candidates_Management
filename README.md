# Candidates Management

A Java service for managing candidate information: create, view, update, delete, search, and filter candidates on multiple criteria, with their skills, work experience and education. Data is persisted in MySQL.

This repository is built **design first**. The product decisions, the database design, the API contract and the scaling path were worked out, reviewed and written down before any code. The implementation follows from them.

**Current state:** backend development is completed. Testing and code review are in progress.

## Status

| Stage | State |
|---|---|
| Requirement analysis and competitor study (LinkedIn, Naukri, Zoho Recruit) | Done |
| Product decisions | Done |
| Database design | Done |
| API design, with an OpenAPI 3.0 spec | Done, except authentication |
| Scaling plan | Done |
| Low-level design (classes, layers, request flow) | Done |
| Backend development | **Completed**; every endpoint runs against MySQL 5.7.30 |
| UI | Completed: a plain JavaScript page for listing, searching and filtering |
| Testing | **In progress**: manual API and UI testing; automated tests are being added |
| Code review | **In progress**: manual review, and a review by a separate AI agent |
| Maven build | Not started; the project currently builds against jars in `lib/` |

## Where to start

| If you have | Read |
|---|---|
| 5 minutes | This page, then the table diagram and sample row in the [DB design](docs/candidates/db-design.md) |
| 15 minutes | Add the [design decisions](docs/design-decisions.md): each one states the alternatives and the tradeoff accepted |
| 30 minutes | Add the [API](docs/candidates/api.md), the [scaling plan](docs/scaling.md) and the [AI usage log](docs/ai-usage.md) |

## The design in numbers

| | |
|---|---|
| Tables | 5: candidates, skills, candidate_skills, work_experience, education_details |
| API endpoints | 17, all described in a linted OpenAPI 3.0 spec |
| Technical decisions recorded | 25, each with its alternatives and tradeoff |
| Product decisions recorded | 15, plus 2 future items |
| AI recommendations I overrode | 20, each with my reason |

## Design highlights

- **Two ids per candidate.** A numeric primary key inside the database, and a UUID as the only id the API exposes. The numeric key keeps indexes small and leaves range partitioning possible; the UUID survives data moves and can't be guessed. ([DD-01](docs/design-decisions.md))
- **Skills are stored twice, on purpose.** A mapping table drives the skills filter through an index, and a copy of the skill ids on the candidate row lets every list read finish in a single query with no join. Both are written in one transaction. ([DD-02](docs/design-decisions.md), [read and write paths](docs/candidates/db-design.md))
- **Skill updates write only what changed.** The client sends the skills to add and remove, and the service touches only those rows. ([DD-15](docs/design-decisions.md))
- **A structured filter with strict validation.** Filters are JSON conditions and nested groups. Each field has a fixed list of comparators, and an invalid filter returns an error that names the failing element and lists what is supported. Every value reaches the database as a bound parameter. ([Filter format](docs/candidates/api.md#filter-format))
- **Indexes follow evidence.** The skills filter is indexed from day one because its access pattern is known. The default sort, the other filters and free-text search run without an index for now, with the cost stated and the next step defined. ([DD-12](docs/design-decisions.md), [DD-25](docs/design-decisions.md))
- **Designed around the database's limits.** MySQL 5.7 does not enforce CHECK constraints, cannot index a JSON array and caps a row at 65,535 bytes. Each affected decision says how the design works within that. ([DB design](docs/candidates/db-design.md))

## Known tradeoffs

Each of these is a deliberate choice, recorded with its reason:

- An unfiltered list sorts the whole table, and search reads every candidate, until the indexes in the scaling plan are added.
- Offset pagination allows deep pages that get slower with depth. Keyset pagination is the planned replacement.
- The mapping table has no unique constraint; the application prevents duplicate skill links.
- CTC amounts are stored as entered, with no currency or period conversion, so a filter compares them as entered.
- Deleting a candidate is permanent and relies on cascading foreign keys.

## How the work is done

1. Understand the requirement and study how competitors handle the same problems.
2. Write the first design myself: the API flow, the DB design and the query access pattern.
3. Review that design with an AI assistant, table by table and endpoint by endpoint, challenging each recommendation and recording every point of disagreement.
4. Review the result again in a fresh session, then write the low-level design and review that.
5. Implement from the approved plan, then test and review the code, both manually and with a separate AI reviewer.

The full process, including where I corrected the AI and where it corrected me, is in the [AI usage log](docs/ai-usage.md).

## Documentation

| Document | What it covers |
|---|---|
| [Candidates: DB design](docs/candidates/db-design.md) | Table diagram, columns, indexes, sample candidate row, read and write paths, sample queries |
| [Candidates: API](docs/candidates/api.md) | Candidate, work experience, education, skills and search endpoints; request and response models; filter format; pagination; errors |
| [Candidates: OpenAPI spec](docs/candidates/openapi.yaml) | Machine-readable API definition (OpenAPI 3.0) |
| [Product decisions](docs/product-decisions.md) | What the product does and doesn't do, and why |
| [Design decisions](docs/design-decisions.md) | Each technical decision with context, alternatives and tradeoffs |
| [Scaling](docs/scaling.md) | How the design evolves for many more users and records |
| [AI usage](docs/ai-usage.md) | How AI was used, how its output was checked, and where its advice was not followed |
| [Implementation plan](docs/implementation-plan.md) | The low-level design: stack, package layout, classes per layer, request flows, tests and build order |
| [Request flow](docs/request-flow.md) | Points to the request flows in the implementation plan |
| [Testing](docs/testing.md) | The test approach; testing is in progress |

## Tech stack

- Java 17, Spring Boot 3.2 (Web, Validation, Data JPA), Liquibase; Maven build to be added
- MySQL 5.7.30 (InnoDB, utf8mb4)
- JUnit 5, Mockito, MockMvc and Testcontainers for tests

## How to run

The Maven build is not added yet, so the project is compiled against library jars in `lib/`, which are not committed. Until the `pom.xml` is added, running it needs those jars in place.

1. Create a MySQL 5.7 schema named `candidates_management` and a user with full rights on it.
2. Put the password in `config/application-local.properties` as `spring.datasource.password=...`, or set the `DB_PASSWORD` environment variable. The user name defaults to `candidates_app` (`DB_USERNAME`), and the URL to a local MySQL on port 3306 (`DB_URL`).
3. Build and run:
   ```bash
   ./scripts/build.sh
   ./scripts/run.sh
   ```
4. The tables and the system skill list are created on first start. The API is served at `http://localhost:8080/recruitcrm/v1`, for example `GET /recruitcrm/v1/skills`.
