# Design Decisions

Each entry gives the context, the decision, the alternatives considered and the tradeoff accepted. Entries are added as decisions are made.

### DD-01 Public UUID alongside an internal BIGINT id
- **Context:** Auto-increment ids are not guaranteed to survive a move to another cluster or data centre, and sequential ids in URLs let anyone guess other records and see how many exist.
- **Decision:** BIGINT auto-increment primary key internally; a UUIDv7 in `CHAR(36) UNIQUE` is the only id exposed in the API.
- **Alternatives:**
  - *Expose the auto-increment id:* one id and one index, but it breaks on cluster moves and lets anyone enumerate records.
  - *UUID as the primary key:* one id, but InnoDB stores rows in primary-key order and copies the primary key into every secondary index, so a long, random key slows inserts and inflates every index. It also doesn't suit range partitioning: a BIGINT id follows insertion order and gives clean numeric ranges, while UUID ranges (possible only for time-ordered v7, via `RANGE COLUMNS` on a 36-character string) are impractical.
  - *Snowflake-style 64-bit ids:* one compact, ordered id, but it needs id-generation infrastructure.
- **Tradeoff:** Two identifiers per row. An external lookup by UUID goes through the UUID index and then the primary key (two index lookups instead of one). Accepted because each single-id alternative costs more.

### DD-02 Skills: mapping table for filtering, plus an id array on candidates for reads
- **Context:** Filtering by skill is a primary use case, and skill filters usually cut the result set down a lot. The candidates table is read-heavy, and every list response includes skills.
- **Decision:** `skills` (cached) plus `candidate_skills` as the source of truth for filtering. A copy of the skill ids lives in `candidates.skills` so reads need no join. Both are written in one transaction.
- **Alternatives:**
  - JSON or string column only: `LIKE '%java%'` cannot use an index, scans every row, and also matches "javascript".
  - Mapping table only: every list read needs a second query.
- **Tradeoff:** Duplicated data and a slightly heavier write path, in exchange for single-query reads and an indexed skills filter.

### DD-03 Ids, not names, in candidates.skills
- **Decision:** Store skill ids; map them to names from the cache on read. The API returns both, as `{id, name}`.
- **Tradeoff:** Renaming a skill never touches candidate rows. The raw column is not human-readable in SQL.

### DD-04 Surrogate primary key on candidate_skills, no unique constraint on the pair
- **Decision:** Single-column `id` primary key (project convention). Duplicate (candidate, skill) pairs are prevented in the application. The read path is optimised; no index is added just to serve writes.
- **Note:** InnoDB needs an index starting with each foreign-key column and creates one only when none exists. It therefore creates an index on `candidate_id` automatically. It creates none for `skill_id`, because the explicit `INDEX (skill_id, candidate_id)` already serves that foreign key.
- **Tradeoff:** A write path that bypasses the application (a script, a future service) could insert duplicates.

### DD-05 CTC stored exactly as entered
- **Decision:** Separate amount, currency and duration columns, with no derived or converted values. The UI reads and writes in the data centre's local currency; the API accepts any currency.
- **Alternatives:** A derived annual-amount column in the same currency; a column converted to one base currency using exchange rates.
- **Filtering:** The server does no currency or duration conversion. CTC criteria compare the stored amount, currency and duration columns exactly as they are. A client that wants to match across durations sends that logic in the criteria (e.g. an OR of a yearly and a monthly condition).
- **Tradeoff:** The server stays simple, and CTC conditions are plain column comparisons that an index can serve. The cost moves to the client: a filter on yearly amounts silently misses candidates who quoted monthly unless the client adds the monthly condition. Exchange-rate conversion was rejected because rates change daily and stored values would go stale.

### DD-06 No spare "future" columns
- **Context:** v1 reserved bigint1–3 and varchar1–3 for future fields.
- **Decision:** Removed. New columns are added through versioned migrations.
- **Tradeoff:** On 5.7, `ADD COLUMN` rebuilds the table. The scaling doc covers online schema-change tools (gh-ost, pt-online-schema-change) and MySQL 8's instant `ADD COLUMN`.

### DD-07 Filters compile to subqueries; joins only to fetch data
- **Decision:** A skills criterion becomes `c.id IN (SELECT candidate_id FROM candidate_skills WHERE ...)`.
- **Why:** No row multiplication or `DISTINCT`. It combines cleanly with AND / OR / NOT. MySQL 5.7 turns a top-level `IN` subquery into a semijoin.

### DD-08 Email and mobile are non-editable
- **Decision:** Email is the candidate's identity. An update that includes email or mobile is rejected.
- **Tradeoff:** Fixing a typo means deleting and re-creating the candidate.

### DD-09 MySQL 5.7.30
- **Tradeoff:** No enforced CHECK constraints, no functional or multi-valued indexes, no instant `ADD COLUMN`, and 5.7 reached end of life in October 2023. Each affected decision documents the limitation.

### DD-10 Explicit work and education status columns
- **Decision:** Keep `work_status` / `education_status` columns, cross-validated: ON_GOING requires `end_date` to be empty; COMPLETED requires `end_date` to be set and on or after `start_date`.
- **Alternative:** Derive the status from `end_date`.

### DD-11 Timestamps as epoch millis, set by the application
- **Decision:** `created_time` and `modified_time` are BIGINT epoch millis, set through an injected `Clock` so tests can control time. Changing work experience or education also updates the candidate's `modified_time`.
- **Tradeoff:** Timezone-free in storage, but unreadable in a SQL client without `FROM_UNIXTIME(x/1000)`. The API converts to and from ISO 8601 (DD-18).

### DD-12 Offset pagination, sorted by modified_time
- **Decision:** Every list is sorted `modified_time DESC, id DESC`. Pagination uses offsets (`page` / `per_page`). No index is created for the sort in the current version.
- **Alternatives:**
  - *Create `INDEX (modified_time, id)` now:* not done, because the real access pattern isn't known yet. Once the API is in use, the access pattern can be observed (slow query log, EXPLAIN on the common filter and sort combinations) and indexes created to match it, rather than guessed up front.
  - *Keyset (page-token) pagination now:* deferred; see Future.
- **Tradeoff:**
  - Without a sort index, MySQL sorts every matching row on each list request. An unfiltered list scans and sorts the whole table.
  - Offsets allow random access to any page, and a deep page makes MySQL read and discard every row before it, so the cost grows with the page number.
  - A record edited while someone is paging moves to the top, so it can repeat or be skipped.
- **Filter indexes follow the same rule:** no composite filter indexes are created now. The skills filter's `(skill_id, candidate_id)` index is the exception, because that access pattern is already known.
- **Future:** Implement keyset (page-token) pagination on an `INDEX (modified_time, id)`. The client can then only move from one page to the next, which removes random access to deep pages, and each page is an ordered index read that stops at the page size. This is the scalable solution (see [scaling.md](scaling.md)).

### DD-13 Hard delete with ON DELETE CASCADE
- **Decision:** Deleting a candidate removes the row permanently. The child tables' foreign keys use `ON DELETE CASCADE`, so the database removes the skills, work experience and education rows in the same statement.
- **Alternatives:** Soft delete; the service deleting child rows explicitly.
- **Tradeoff:** The least code and no way to leave orphan rows. But cascaded deletes aren't written to the binlog as row events, so a change-data-capture pipeline would miss them, and partitioned tables can't have foreign keys at all.
- **Future:** A generic delete layer in the service. It walks a record's children, and their children, and deletes from the bottom up before deleting the parent. Every delete is then an explicit statement, which works without foreign keys and is visible to change data capture.

### DD-14 JSON filter format
- **Decision:** List filters are a JSON object, `{"criteria": …}`. The criteria is either one condition (`field.api_name`, `comparator`, `value`) or a `group` of conditions and nested groups joined by `group_operator` (`and` / `or`).
- **Alternative:** Zoho-CRM-style string criteria, `(field:operator:value)and(...)`.
- **Why:** The structure can be validated against a JSON schema, needs no custom string parser or escaping rules, and nests naturally. It maps one-to-one onto the compiler's tree.
- **Tradeoff:** It's more verbose. Sent as a URL-encoded query parameter, a large filter can hit URL length limits, so the `filters` value is capped at 4000 characters. A `POST /candidates/search` endpoint with the filter in the body is the fallback if longer filters are ever needed.

### DD-15 Skills updates write only the delta
- **Decision:** An update carries only the skill changes: `{"id": 52}` to associate a skill and `{"id": 45, "_delete": null}` to remove one. The service reads the candidate's current skill ids from `candidate_skills`, inserts only the ones not yet associated and deletes only the ones present. Unchanged rows aren't touched, and skills already associated don't need to be sent.
- **Alternative:** The client sends the full list and the server deletes all of the candidate's mapping rows and re-inserts them, or computes the difference itself.
- **Why:** Typical edits change one or two skills. A delta means fewer writes and index updates, smaller transactions and binlog, and only real changes for a future change-data-capture pipeline.
- **Tradeoff:** One extra indexed read per update that includes skills. The current set comes from the mapping table (the source of truth) rather than the `candidates.skills` copy, so the delta stays correct even if the copy drifts. The version check on the candidate row locks it first, so concurrent updates to the same candidate can't compute conflicting deltas.

### DD-16 Skill limit of 15 per candidate
- **Decision:** A candidate can have at most 15 skills, each up to 50 characters. The limit is an application setting.
- **Why:** Start small and raise it after a scalability check, once the cost of the skills filter and the mapping table is measured.
- **Tradeoff:** Some candidates will want to list more. Raising the limit needs no migration: `candidates.skills` is VARCHAR(10000) in the `ascii` character set, which holds about 475 ids. The ascii character set keeps the column at 10,000 bytes of MySQL's 65,535-byte row limit; in utf8mb4 it would reserve 40,000.

### DD-17 Work and education dates as epoch millis
- **Decision:** `start_date` and `end_date` are BIGINT epoch millis (midnight UTC of the day), like every other time value in the schema. The API works at month precision (`{month, year}`); the server stores the first day of the month for the start and the last day of the month for the end.
- **Alternative:** MySQL `DATE` columns.
- **Tradeoff:** One time format across the schema. The values aren't readable in a SQL client, a calendar date needs a fixed timezone convention (UTC). The API can't record an exact day.

### DD-18 API times in ISO 8601, in the data centre's time zone
- **Decision:** The DB stores epoch millis. The API returns and accepts times as ISO 8601 with an offset, in the DC's time zone (e.g. `2026-12-17T13:24:37+05:30` for an India DC). The conversion happens in the API layer, in both directions, including time values in filters.
- **Alternative:** Epoch millis in the API as well.
- **Tradeoff:** Readable for API users and unambiguous because the offset is included. The API loses millisecond precision, clients in another time zone must convert, and the DC time zone becomes a server setting that every instance must share.

### DD-19 204 No Content when nothing is found
- **Decision:** The list API returns 204 with no body when there are no candidates or none match the filter. Get by id returns 204 when no candidate has that id, including a malformed id.
- **Alternatives:** 200 with an empty array for the list; 404 for an unknown id.
- **Tradeoff:** One rule for "nothing to return", and no error handling needed on the client for an empty result. The cost: a client can't tell a mistyped or deleted id from a genuinely empty result, since 404 is the conventional signal for that, and it must check the status before parsing a body.

### DD-20 Request limits
- **Decision:** At most 5 candidates per create request. `per_page` is validated by the server, with a maximum of 50 and a default of 20. Both are server settings and can be raised after load testing.
- **Tradeoff:** Small limits keep each request's transaction and response small. Bulk imports need many requests until the create limit is raised.

### DD-21 Strict filter validation
- **Decision:** Each field supports a fixed list of comparators, and the comparator fixes the shape of `value`: an array of exactly 2 for `between`, an array for `in`, a single value for the rest. Anything else returns `INVALID_QUERY`. An unsupported comparator's error lists the comparators the field does support.
- **Why:** The client gets an actionable error instead of an empty or wrong result, and no unvalidated input reaches the SQL builder.

### DD-22 Work experience and education as separate endpoints
- **Decision:** Entries are managed under `/candidates/{id}/work_experience` and `/candidates/{id}/education_details`. They can't be sent in the candidate create or update request. Get candidate by id returns them only when asked, through `include_inner_details=$.work_experience,$.education_details`.
- **Why separate endpoints:** Updating entries inside the candidate request doesn't work with the fields alone. Each row in the nested array would need an extra key to say which operation it is (add this row, update that one, delete another), plus the row's id. That is effectively a second API hidden inside the candidate body, so it is exposed as a real one, where the HTTP method and the URL state the operation.
- **Alternatives:** Nested arrays in the candidate create request; always embedding them in get by id.
- **Tradeoff:** Candidate create stays simple, and the common get-by-id call stays a single query; the caller pays for inner details only when it needs them. Entering a full profile takes several requests.

### DD-23 Entry rules: month-and-year periods, mandatory status, no entry version
- **Decision:**
  - Periods are objects, `start_period` and `end_period`, each `{month, year}`.
  - `work_status` / `education_status` must always be sent and must agree with `end_period`.
  - Entries have no `version`; the last update wins. Each entry write still bumps the candidate's `version`.
  - No pagination on entry lists; a candidate can have at most 50 entries of each kind.
  - Two validations on every entry endpoint. *Limit:* an add fails if the candidate's existing entries plus the new ones would exceed 50. The count is taken after the candidate row is locked by its version bump, so two concurrent adds can't both pass. *Ownership:* an entry is always looked up by its own id and the candidate id together (`WHERE uuid = ? AND candidate_id = ?`), so an entry can't be read, changed or deleted through another candidate's URL.
- **Alternatives:** Date strings (`2021-06-01`); deriving the status from the end period; a version per entry.
- **Tradeoff:** Month precision matches how people state employment and education, and removes time-zone handling for dates, but an exact day can't be recorded. A mandatory status is redundant with the end period, so the two are cross-validated. Without an entry version, two people editing the same entry can overwrite each other.

### DD-24 System-defined skills, referenced by numeric id
- **Decision:** Skills are a fixed list maintained by the system. Candidate create and update take skill ids, responses return `{id, name}`, and `GET /skills` lets a client read the list. The skills filter accepts a skill id, and also a skill name. There is no API to create a skill. The id is the skill's numeric id, not a UUID.
- **Alternatives:** Free-text skill names that create a skill on first use; accepting either an id or a name; a UUID per skill.
- **Why:** A fixed list keeps skills canonical: no "js" next to "javascript", no typos, and a filter on a skill finds every candidate who has it. Skills are shared reference data with nothing private, so a numeric id exposes nothing.
- **Tradeoff:** A candidate can't list a skill that isn't in the system yet; adding one needs a migration (or, later, an admin API). Clients must look ids up before writing.

### DD-25 Search without an index, for now
- **Decision:** Free-text search uses `LIKE '%term%'` on each searched column (name, email, mobile, current title, current company, summary), plus skill names matched through the skills cache and the mapping table. No search index is created. It is a separate endpoint, `GET /candidates/search`, and can be combined with filters.
- **Alternatives:** An InnoDB `FULLTEXT` index now; a search engine now.
- **Why:** It is the simplest thing that meets the requirement, it matches text anywhere in a field (which `FULLTEXT` can't do), and it adds no write cost. The effort is better spent on a real search engine later than on tuning MySQL full-text search.
- **Tradeoff:** Every search reads every candidate that passes the filter, so the cost grows with the table. There is no relevance ranking and no typo tolerance.
- **Future:** First a `FULLTEXT` index, which makes word and prefix searches indexed inside MySQL. Then a search-optimised engine such as Elasticsearch (built on Lucene), fed from MySQL, for ranking, typo tolerance and search across any field (see [scaling.md](scaling.md)).

