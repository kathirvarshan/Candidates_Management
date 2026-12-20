# AI Usage

## How I used AI in this project

The steps I did myself come first: understanding the requirement and writing the first design. AI came in as a reviewer of my design, then as the implementer of a plan I had approved, and finally as a second reviewer of the code.

```mermaid
flowchart TD
    A[1. Understand the requirement and analyse competitors] --> B["2. Design V1: API flow, DB design and query access pattern"]
    B --> C[3. Discuss V1 with AI in plan mode]
    C --> D[4. Generate V2 from the discussion]
    D --> E[5. Discuss V2 with AI in a new session]
    E --> F[6. Generate V3]
    F --> G[7. Design the LLD]
    G --> H[8. Review the LLD with AI]
    H --> I[9. Generate the complete implementation plan]
    I --> J[10. Write the implementation from the plan]
    J --> K[11. API and UI testing]
    K --> L[12. Code review, manually and by a new AI agent in parallel]
    L --> M[13. Final submission]
```

| # | Step | Who | AI tool and model | Status |
|---|---|---|---|---|
| 1 | Understand the requirement; analyse competitors (LinkedIn, Naukri, Zoho Recruit) | Me | — | Done |
| 2 | Design V1: the API flow, the DB design and the query access pattern, with tradeoffs | Me | — | Done |
| 3 | Discuss V1 with AI, table by table and API by API, in plan mode so no code is written | Me + AI | Claude Code, Fable 5.2 | Done |
| 4 | Generate V2 of the design from that discussion (the docs in this repository) | AI, decisions by me | Claude Code, Fable 5.2 | Done |
| 5 | Discuss V2 with AI in a new session, so the review isn't anchored on the first discussion | Me + AI | Claude Code | Done |
| 6 | Generate V3 | AI, decisions by me | Claude Code | Done |
| 7 | Design the low-level design (LLD): classes, layers, request flow | Me | — | Done |
| 8 | Review the LLD with AI | Me + AI | Claude Code, Fable 5.2 | Done |
| 9 | Generate the complete implementation plan from the finished design | AI, approved by me | Claude Code | Done |
| 10 | Write the implementation from the plan | AI, reviewed by me | Claude Code, Opus 5.5 | Done: backend development completed |
| 11 | API testing and UI testing | Me + AI | Playwright | In progress |
| 12 | Code review, manually and by a new AI agent in parallel. The agent has not seen the implementation session | Me + AI | Claude Code | In progress |
| 13 | Submission | Me | — | Submitted with backend development completed; testing and code review continue |

**Why this order**
- **Design before AI.** V1 was mine, so the AI reviewed a design instead of producing one, and every change from V1 has a recorded reason (see the tables below).
- **A stronger model for design review, a faster one for implementation.** Design mistakes are the expensive ones, so the reviews use the most capable model. Implementation follows an approved plan, which needs less judgement.
- **New sessions for second reviews.** A fresh session, or a new agent, doesn't inherit the earlier discussion's assumptions, so it catches what the first one accepted too easily.

## How AI output was validated

- I challenged every recommendation with my own use case (read-heavy workload, a skills filter that narrows results a lot, a local currency per data centre).
- I asked for the underlying mechanism (index nested-loop joins, InnoDB foreign-key indexes, MySQL row-size limits) rather than accepting conclusions as given.
- I ran every endpoint against a real MySQL 5.7 database, including the error cases, and checked the stored rows directly.
- In progress: automated tests, and a code review by a separate AI agent that has not seen the implementation session.

## Where I did not follow the AI's recommendation

| Topic | AI recommended | What I decided | Why |
|---|---|---|---|
| Database | PostgreSQL | MySQL 5.7.30 | My choice; the 5.7 limits are documented in each affected decision |
| Primary key on the mapping table | Composite `(skill_id, candidate_id)` | Single-column `id` | Project convention; simpler ORM mapping |
| Unique `(candidate_id, skill_id)` | Add the constraint | Deduplicate in the application | The read path is the priority; no index just for writes |
| CTC | Derived annual-amount column (same currency) | Store amount, currency and duration only; no conversion on the server, the client sends duration logic in the criteria | Avoid derived values; exchange rates change daily; keep the server simple |
| Email / mobile | Editable | Non-editable | Email is the candidate's identity |
| Work / education status | Derive from `end_date` | Explicit column with cross-validation | — |
| Timestamps | DATETIME(3) in UTC | BIGINT epoch millis | Timezone-free in storage |
| Pagination | Keyset | Offset now, keyset as the scaling path | Simpler for this scope |
| Delete | Soft delete; later, the service deleting child rows explicitly | Hard delete with `ON DELETE CASCADE` now; a generic bottom-up delete layer later | Least code for the current scope |
| Work / education dates | `DATE` columns | Epoch millis | One time format across the schema |
| Time format in the API | Epoch millis, matching the DB | ISO 8601 in the DC time zone | Readable for API users |
| Empty list | 200 with an empty array | 204 with no body | One rule for "nothing to return" |
| Unknown id on get | 404 | 204 with no body | Same rule as the empty list |
| LinkedIn URL | Require a `/in/<slug>` profile path; accept `linkedin.com` and normalise it | Must start with `https://www.linkedin.com/` | Simpler rule; company and other LinkedIn URLs are valid |
| Inner details on get by id | Always include work experience and education | Only when requested through `include_inner_details` | The common call stays a single query |
| Period format | Date strings such as `2021-06-01` or `2021-06` | `{month, year}` objects | Month precision is how people state it |
| Entry status | Optional; derived from the end period when omitted | Always sent by the client | Explicit input, cross-validated |
| Skills in requests | Accept either a skill id or a name, creating new skills from names | Ids only, from a fixed system list, with a `GET /skills` API | Keeps skills canonical |
| Search | An InnoDB `FULLTEXT` index now | `LIKE` with no index now; `FULLTEXT` and then a search engine as the scaling path | Simplest way to meet the requirement; invest in a real search engine later |
| Create and page limits | 100 per create; `per_page` up to 200 | 5 per create; `per_page` up to 50 | Start small and raise after load testing |
| Skill limit | 50 per candidate | 15, raised after a scalability check | Start small and measure |

## Where I corrected the AI

- **JSON "parsing" cost:** the AI said a skills string has to be parsed on every filter. I pointed out that `LIKE` on a VARCHAR does no parsing. The AI agreed: the real cost is the full table scan (a leading `%` cannot use an index), plus false matches such as "javascript" for "java".
- **Skills storage:** the AI first pushed for the mapping table only. I raised the cost of loading skills on every list read. Together we arrived at the mapping table plus an id array on the candidate row.

## Where the AI corrected me

- **VARCHAR(65536)** for the skills column is invalid in MySQL. The row limit is 65,535 bytes shared by all columns, at up to 4 bytes per character in utf8mb4. The column is now sized from the maximum skill count.
- **"One index is enough with the string column":** the mapping table still needs its filter index, and InnoDB creates an index on the `candidate_id` foreign key automatically anyway.
- **"Single join query instead of two":** a plain join with `WHERE skill = ?` and `LIMIT` returns only the filtered skill for each candidate, and LIMIT counts rows rather than candidates.
- **"Default list uses the PK index":** sorting by `modified_time` needs its own index; the primary key does not help.
