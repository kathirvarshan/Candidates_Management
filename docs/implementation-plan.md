# Implementation Plan (Low-Level Design)

This document turns the agreed design into a build plan: the stack, the package layout, the classes in each layer, how each kind of request flows through them, and the order of work. The behaviour it implements is defined in the [API doc](candidates/api.md), the [DB design](candidates/db-design.md) and the [design decisions](design-decisions.md); where this plan and those documents disagree, those documents win.

> **Status:** backend development is completed as described here, and every endpoint runs against MySQL 5.7.30. Testing and code review are in progress. The Maven build is not added yet.

## 1. Stack

| Concern | Choice | Note |
|---|---|---|
| Language | Java 17 | |
| Framework | Spring Boot 3.x (Web, Validation, Data JPA) | |
| Build | Jars on the classpath for now; Maven later | The library jars are placed in a `lib/` folder (not committed) and the project is compiled and run against them. A `pom.xml` listing the same libraries and versions is added before submission, so reviewers can build with one command |
| Database | MySQL 5.7.30, InnoDB, utf8mb4 | Run locally with docker-compose |
| Persistence | Spring Data JPA (Hibernate) | Simple reads and writes through repositories; list, filter and search through one custom query class using JPA Specifications |
| Schema | Versioned SQL scripts, run by Liquibase at startup | Hibernate only validates the schema (`ddl-auto=validate`); it never creates it |
| JSON | Jackson, `snake_case` naming strategy | |
| Tests | JUnit 5, Mockito, MockMvc, Testcontainers | Integration tests run against real MySQL 5.7 |

**Checked during phase 1**
- **Spring Boot 3.2.12 with Hibernate 6.4.10.** Hibernate logs a warning at startup that MySQL 5.7 is below its minimum supported version (8.0). Schema validation and every query the application runs work correctly on 5.7.30; the warning is accepted and noted here.
- **Migration tool: Liquibase**, with plain SQL changelogs. It runs against MySQL 5.7 without restrictions.
- **Database for development:** a local MySQL 5.7.30 with a dedicated schema and user. No container is used yet.
- **The jar set:** 72 runtime jars and 27 test jars, resolved once from the Spring Boot 3.2.12 dependency list and placed in `lib/` and `lib-test/`.

## 2. Package layout

Packages are grouped by feature, with shared code in `common`.

```
com.candidates
├── CandidatesApplication
├── common
│   ├── config        AppProperties, ClockConfig, JacksonConfig
│   ├── error         ErrorCode, ApiException, GlobalExceptionHandler
│   ├── api           WriteResult, PageInfo, PageResult, Paging, Responses, JsonRecords
│   ├── validation    RecordValidator, OnCreate
│   ├── time          TimeMapper (epoch millis ↔ ISO 8601 in the DC zone), Period
│   ├── id            UuidV7Generator
│   └── logging       RequestLoggingFilter
├── candidate
│   ├── CandidateController        candidates, search, and each candidate's work experience and education
│   ├── CandidateService, CandidateWriter
│   ├── CandidateRepository, CandidateQueryRepository
│   ├── CandidateEntity, SkillIdListConverter
│   ├── CandidateMapper
│   ├── dto           CandidateRequest, CandidateListBody, CandidateResponse, CtcDto, SkillRef
│   ├── filter        FilterParser, FilterNode (Condition, Group), FilterField, CandidateSpecifications
│   └── search        SearchSpecifications
├── skill
│   ├── SkillController, SkillCache
│   ├── SkillRepository, SkillEntity
│   ├── CandidateSkillRepository, CandidateSkillEntity, CandidateSkillService
│   └── dto           SkillResponse
├── workexperience
│   ├── WorkExperienceService, WorkExperienceWriter   (endpoints are in CandidateController)
│   ├── WorkExperienceRepository, WorkExperienceEntity
│   └── dto           WorkExperienceRequest, WorkExperienceListBody, WorkExperienceResponse
├── education         (same shape as workexperience)
└── entry             EntryRules, shared by work experience and education
```

## 3. Layers and their rules

| Layer | Does | Never does |
|---|---|---|
| Controller | Reads path, query and body; calls one service method; picks the HTTP status (200, 201, 204, 207) | Business rules, database access |
| Service | Validation, business rules, transactions, mapping between API and DB classes | HTTP details |
| Repository | Database access only | Business rules |

- **Two controllers.** `SkillController` serves the skill list. `CandidateController` serves candidates, search, and each candidate's work experience and education, since all of them live under `/candidates`. It holds 16 endpoints but stays a thin routing layer: work experience and education each have their own service, writer and repository, so the logic is not mixed.
- **API classes and DB classes are separate.** Request and response classes are Java records under `dto`. Entities are plain classes under each feature. A hand-written mapper per feature converts between them, so the mapping is easy to read and to explain.
- **Transactions** are declared on service methods with `@Transactional`.

## 4. Database classes

| Entity | Table | Notes |
|---|---|---|
| `CandidateEntity` | candidates | `skills` is a `List<Long>` converted to and from the `[7,12,45]` string by `SkillIdListConverter`. `version` is a plain column managed by the service, not JPA's `@Version` (see section 7) |
| `SkillEntity` | skills | Read-only at runtime |
| `CandidateSkillEntity` | candidate_skills | Its own entity with a surrogate id. **Not** a `@ManyToMany` mapping, which would delete and re-insert all rows on change |
| `WorkExperienceEntity` | work_experience | `candidateId` is a plain `Long` column |
| `EducationEntity` | education_details | Same |

- **No `@OneToMany` or `@ManyToOne` relationships.** Child tables hold the parent's id as a plain column. Entries are loaded with an explicit repository call, and only when asked for, so there is no lazy loading and no N+1 risk.
- **Deletes rely on `ON DELETE CASCADE`** in the schema (DD-13). The service deletes the candidate row only.
- **Times** are `long` epoch millis in entities. `TimeMapper` converts at the API boundary.

**Repositories**

| Repository | Methods beyond the defaults |
|---|---|
| `CandidateRepository` | `findByUuid`, `findByUuidForUpdate` (row lock), `existsByEmail` |
| `CandidateQueryRepository` (custom, uses `EntityManager`) | `findPage(Specification, page, perPage)`: applies the sort, fetches `perPage + 1` rows, runs no count query |
| `SkillRepository` | `findAll`, `findByNameStartingWith` with paging |
| `CandidateSkillRepository` | `findSkillIdsByCandidateId`, `deleteByCandidateIdAndSkillIdIn` |
| `WorkExperienceRepository`, `EducationRepository` | `findByUuidAndCandidateId` (the ownership check), `findByCandidateIdOrderByStartDateDesc`, `countByCandidateId` |

## 5. Validation

Validation happens in three places, each for a different kind of rule.

| Kind of rule | Where | How |
|---|---|---|
| Field rules: mandatory, length, format, range, enum | On the request records | Bean Validation annotations (`@NotBlank`, `@Size`, `@Email`, `@Pattern`, `@Min`), plus `@Valid` on nested objects such as CTC and period |
| Cross-field rules within one entry: status against end period, end not before start, start not in the future | `EntryRules` | One class, called on create and again on update after the change is applied, so the stored entry is always checked as a whole |
| Rules that need stored data: duplicate email, skill exists, limits of 15 and 50, entry ownership, version conflict | Services | Explicit checks that throw `ApiException` |

**Per-record validation.** Create endpoints return one result per record, so the request body is **not** annotated with `@Valid` at the controller. `RecordValidator` wraps the Bean Validation `Validator`; the service calls it for each record and turns the violations into that record's error result. The annotations stay on the records; only the trigger moves.

**Request-level checks** (malformed JSON, missing or empty array, too many records, bad `page` or `per_page`) fail the whole request with a single error.

**Error codes from violations.** A violated `@NotNull` or `@NotBlank` becomes `MANDATORY_NOT_FOUND`; any other violation becomes `INVALID_DATA`. `details.api_name` is the field's JSON name.

**Partial update.** An update body is read as raw JSON, so the service can see which fields were sent: a field that is absent is left alone, and a field sent as `null` is cleared. The same JSON is also bound to the request record, so the values that were sent go through the same annotations as on create. `email`, `mobile_no` and the read-only fields are rejected with `NOT_ALLOWED` if present. No extra library is needed.

## 6. Errors

- `ErrorCode` is an enum of the codes in the API doc, each with its HTTP status.
- `ApiException` carries an `ErrorCode` and a `details` map.
- `GlobalExceptionHandler` (`@RestControllerAdvice`) is the only place that builds error bodies:

| Exception | Response |
|---|---|
| `ApiException` | Its code, status and details |
| Malformed JSON, unknown property | 400 `INVALID_REQUEST` |
| Bad query parameter | 400 `INVALID_DATA` |
| Anything else | 500 `INTERNAL_ERROR` with the request id; the stack trace goes to the log, never to the client |

- **204 responses** are returned by controllers when a service returns nothing: an empty list, or an unknown id on a read. Path ids are read as `String`, so a malformed UUID reaches the service and ends as 204 instead of a framework 400.

## 7. Request flows

### Create candidates (`POST /candidates`)
1. Controller: reject a missing or empty array, or more than 5 records.
2. Service, for each record, independently:
   1. `RecordValidator` checks the field and cross-field rules.
   2. Check each skill id against `SkillCache`; check there are at most 15.
   3. `CandidateWriter.create` runs in **its own transaction**: insert the candidate (new UUIDv7, times from the `Clock`, version 1, skills id list), then insert the `candidate_skills` rows.
   4. A unique-key violation on email becomes `DUPLICATE_DATA`.
3. Controller: 201 if all succeeded, 207 if some failed, 400 if all failed.

`CandidateWriter` is a separate bean so that each record gets a real transaction boundary; a method called within the same class would not.

### Get one candidate
1. `findByUuid`; none → 204.
2. Parse `include_inner_details`; an unknown value → `INVALID_DATA`. Load work experience and education only if requested.
3. Map to the response: skill ids → `{id, name}` from `SkillCache`; times → ISO 8601.

### List and filter
1. Validate `page` and `per_page`.
2. `FilterParser` turns the `filters` JSON into a tree of `Condition` and `Group` nodes, enforcing the limits on size, condition count and depth.
3. While parsing, each condition is checked against `FilterField` (per field: its type, its allowed comparators, its entity attribute) and the comparator-and-value shape rules. Failures are `INVALID_QUERY` with `path` and, for a bad comparator, `supported_comparators`.
4. `CandidateSpecifications` converts the tree to a JPA `Specification`. A group becomes `and(...)` or `or(...)`. A skills condition becomes an `IN` subquery on `CandidateSkillEntity`. Values are always bound parameters.
5. `CandidateQueryRepository.findPage` runs one query. `more_records` is true when `perPage + 1` rows came back. No rows → 204.

### Search
1. Validate `word`; split it into terms; escape `%`, `_` and `\`.
2. `SearchSpecifications` builds, per term, an `OR` of `LIKE` on the searched columns, plus a skills subquery for skill names in `SkillCache` that contain the term. Terms are joined with `AND`.
3. Combine with the filter `Specification` if `filters` was sent, then run through `findPage` as above.

### Update a candidate (`PATCH /candidates/{id}`)
One transaction:
1. `findByUuidForUpdate` locks the row; none → 404.
2. Compare the request's `version` with the stored one; different → `CONFLICT`.
3. Reject `email` or `mobile_no` if sent; validate the fields that were sent.
4. If `skills` was sent, `CandidateSkillService.applyChanges` reads the current ids from `candidate_skills`, works out the rows to insert and delete, checks the limit of 15, writes them, and returns the new id list (DD-15).
5. Apply the sent fields, set `modified_time`, increment `version`, save.

The version is compared explicitly because JPA's `@Version` compares against the row it loaded, not the value the client sent. The row lock makes the compare-and-update safe against a concurrent request.

### Work experience and education
Every write locks the parent candidate first (`findByUuidForUpdate`), then:
- **Add:** validate each entry; count existing entries and reject if the total would exceed 50; insert; bump the candidate's `modified_time` and `version`; return `candidate_version`.
- **Update and delete:** load the entry with `findByUuidAndCandidateId` (the ownership check); not found → 404; apply; re-check the status rule on the merged result; bump the candidate.
- **Reads:** unknown candidate or entry → 204.

`Period` (`{month, year}`) converts to epoch millis: the first day of the month for a start, the last day for an end, at midnight UTC.

### Skills
`SkillCache` loads every skill at startup into two maps (by id, by name) and reloads from the database on a miss. `GET /skills` is served from the cache, with paging done in memory, since the list is small and fixed.

## 8. Cross-cutting pieces

| Piece | Design |
|---|---|
| Settings | `AppProperties` binds `app.*`: max candidates per create (5), max skills (15), max entries (50), max `per_page` (50), filter limits, DC time zone |
| Time | A `Clock` bean is injected wherever "now" is needed, so tests can fix the time |
| Ids | `UuidV7Generator` produces time-ordered UUIDs |
| Logging | `RequestLoggingFilter` assigns a request id, puts it in the logging context and the `X-Request-Id` response header, and logs method, path, status and duration. Request and response bodies are never logged, since they contain personal data |
| Schema | Liquibase SQL changelogs: `001` tables and indexes, `002` the system skills (72 of them) |
| Base path | `/recruitcrm/v1` |
| Authentication | Not designed; out of scope for this plan |

## 9. Tests

| Level | What | Tooling |
|---|---|---|
| Unit | Validators and custom constraints, `FilterParser`, `FilterValidator`, the skills delta logic, `Period` and `TimeMapper` conversions | JUnit 5, Mockito |
| Repository and query | Specifications against real data: each comparator, nested groups, skills subquery, search terms, paging and `more_records` | Testcontainers with MySQL 5.7 |
| API | Every endpoint: success, each error code, 204 cases, 207 partial success, version conflict, limits, ownership | MockMvc with Testcontainers |
| Design claims | The list API runs exactly one SQL statement; a skills update writes only the changed rows | SQL statement counting in the test |

## 10. Build order

Each phase ends with something that runs and is tested.

| Phase | Deliverable |
|---|---|
| 1 | Project skeleton, the library jars gathered in `lib/` with their versions recorded, MySQL schema and migration scripts, the **Verify** items resolved, application starts and validates the schema |
| 2 | Common pieces: errors and handler, settings, clock, UUID generator, request logging, response envelopes |
| 3 | Skills: entity, cache, `GET /skills` |
| 4 | Candidates: create, get by id, delete |
| 5 | Candidate update, including the skills delta and the version check |
| 6 | List with pagination, then filters |
| 7 | Search |
| 8 | Work experience, then education, then `include_inner_details` |
| 9 | Remaining tests, design-claim tests, the Maven `pom.xml`, README run instructions, final pass over the docs |
