# AI Usage

## Where and how AI was used

| Phase | How AI was used |
|---|---|
| Design review | I wrote v1 of the table and API design myself, then reviewed it table by table with an AI assistant (Claude Code) in a back-and-forth discussion. |
| Implementation | _TBD_ |
| Testing | _TBD_ |
| Documentation | _TBD_ |

## How AI output was validated

- I challenged every recommendation with my own use case (read-heavy workload, a skills filter that narrows results a lot, a local currency per data centre).
- I asked for the underlying mechanism (index nested-loop joins, InnoDB foreign-key indexes, MySQL row-size limits) rather than accepting conclusions as given.
- _TBD:_ EXPLAIN plans on seeded data, and automated tests.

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
