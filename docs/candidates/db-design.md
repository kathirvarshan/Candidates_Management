# Candidates Module: DB Design

**Database:** MySQL 5.7.30, InnoDB, `utf8mb4` / `utf8mb4_unicode_ci`.

> **Status:** all five tables are agreed.
> Decisions and tradeoffs: [design-decisions.md](../design-decisions.md).

## Table diagram

```mermaid
erDiagram
    CANDIDATES ||--o{ CANDIDATE_SKILLS : "has"
    SKILLS ||--o{ CANDIDATE_SKILLS : "assigned in"
    CANDIDATES ||--o{ WORK_EXPERIENCE : "has"
    CANDIDATES ||--o{ EDUCATION_DETAILS : "has"

    CANDIDATES {
        bigint id PK "internal, never exposed"
        char36 uuid UK "public id, UUIDv7"
        varchar100 first_name "NOT NULL"
        varchar100 last_name
        varchar254 email UK "NOT NULL, non-editable"
        varchar20 mobile_no "E.164, non-editable"
        varchar512 photo_key "S3 object key"
        varchar250 address
        varchar100 city
        char2 country "ISO-3166"
        varchar10000 skills "JSON array of skill ids (read copy), ascii"
        varchar2500 summary
        varchar256 current_title
        varchar256 current_company
        int total_experience_months
        int notice_period_days
        varchar20 status "ACTIVE / PLACED / BLACKLISTED"
        bigint current_ctc_amount
        char3 current_ctc_currency "ISO-4217"
        varchar10 current_ctc_duration "day / month / year"
        bigint expected_ctc_amount
        char3 expected_ctc_currency
        varchar10 expected_ctc_duration
        varchar250 linkedin_url
        bigint created_time "epoch millis"
        bigint modified_time "epoch millis"
        int version "optimistic lock"
    }

    SKILLS {
        bigint id PK
        varchar50 name UK "lower-cased, trimmed"
    }

    CANDIDATE_SKILLS {
        bigint id PK
        bigint candidate_id FK
        bigint skill_id FK
    }

    WORK_EXPERIENCE {
        bigint id PK
        char36 uuid UK
        bigint candidate_id FK
        varchar256 company_name
        varchar256 job_title
        varchar256 location
        varchar20 job_type "onsite / remote / hybrid"
        varchar2500 work_summary
        bigint start_date "epoch millis"
        bigint end_date "epoch millis, NULL when ongoing"
        varchar20 work_status "ON_GOING / COMPLETED"
        bigint created_time "epoch millis"
        bigint modified_time "epoch millis"
    }

    EDUCATION_DETAILS {
        bigint id PK
        char36 uuid UK
        bigint candidate_id FK
        varchar256 institute_name
        varchar256 department
        varchar256 degree
        varchar20 degree_type "diploma / bachelor / master / doctorate"
        bigint start_date "epoch millis"
        bigint end_date "epoch millis, NULL when ongoing"
        varchar20 education_status "ON_GOING / COMPLETED"
        bigint created_time "epoch millis"
        bigint modified_time "epoch millis"
    }
```

## MySQL 5.7 constraints that shape the design

- **CHECK constraints are not enforced** (they arrive in 8.0.16), so all validation happens in the application layer.
- **JSON arrays cannot be indexed** (multi-valued indexes arrive in 8.0.17). Skills use a mapping table for filtering.
- **Charset must be set explicitly.** The server default is latin1, so `utf8mb4` is set on every table to support names such as José.
- **Strict SQL mode** (`STRICT_TRANS_TABLES`) is relied on, so oversized values fail instead of being silently truncated.
- **Row size limit:** 65,535 bytes shared by all non-TEXT columns, at up to 4 bytes per character in utf8mb4. VARCHAR sizes come from real limits.

## candidates

| Column | Type | Rules |
|---|---|---|
| id | BIGINT PK AUTO_INCREMENT | Internal id; never exposed |
| uuid | CHAR(36) UNIQUE | Public id (UUIDv7, generated in the app) |
| first_name | VARCHAR(100) NOT NULL | Unicode letters, space, `'`, `-`, `.` |
| last_name | VARCHAR(100) | Same rule |
| email | VARCHAR(254) NOT NULL UNIQUE | Non-editable. The case-insensitive collation makes the unique check case-insensitive |
| mobile_no | VARCHAR(20) | E.164 (`+919800000001`); non-editable |
| photo_key | VARCHAR(512) | S3 object key, not a URL |
| address | VARCHAR(250) | |
| city | VARCHAR(100) | |
| country | CHAR(2) | ISO-3166 alpha-2 |
| skills | VARCHAR(10000) CHARACTER SET ascii | JSON array of skill ids. Read copy for responses; written in the same transaction as `candidate_skills` |
| summary | VARCHAR(2500) | |
| current_title / current_company | VARCHAR(256) | Entered by the candidate |
| total_experience_months | INT | ≥ 0 |
| notice_period_days | INT | ≥ 0 |
| status | VARCHAR(20) | `ACTIVE` / `PLACED` / `BLACKLISTED` (Java enum) |
| current_ctc_amount | BIGINT | Whole currency units, ≥ 0 |
| current_ctc_currency | CHAR(3) | ISO-4217 |
| current_ctc_duration | VARCHAR(10) | `day` / `month` / `year` |
| expected_ctc_* | same as current_ctc_* | |
| linkedin_url | VARCHAR(250) | Must start with `https://www.linkedin.com/` |
| created_time | BIGINT | Epoch millis, set by the app |
| modified_time | BIGINT | Epoch millis, set by the app; also bumped when work experience or education changes |
| version | INT | Incremented on every update |

**Indexes:**
- Agreed: `PRIMARY KEY (id)`, `UNIQUE (uuid)`, `UNIQUE (email)`.
- No index backs the default sort (`modified_time DESC, id DESC`) in the current version. `INDEX (modified_time, id)` is the future step, together with keyset pagination.
- No composite filter indexes in the current version. They will be created from the observed access pattern (slow query log, EXPLAIN), not guessed up front. The skills filter is the exception: its pattern is known, so `candidate_skills` has its index from the start.
- No index backs free-text search in the current version; it uses `LIKE` on each searched column. A `FULLTEXT` index, and later a search engine, are the scaling path.

## skills

| Column | Type | Rules |
|---|---|---|
| id | BIGINT PK AUTO_INCREMENT | |
| name | VARCHAR(50) UNIQUE | Lower-cased and trimmed |

Skills are a fixed, system-defined list, loaded by migration scripts. There is no API to create, rename or delete one. The whole table is cached in the application at startup; on a cache miss (a skill added by a later migration), the cache loads it from the DB.

## candidate_skills

The source of truth for skill filtering.

| Column | Type | Rules |
|---|---|---|
| id | BIGINT PK AUTO_INCREMENT | Single-column PK, by convention |
| candidate_id | BIGINT FK → candidates | |
| skill_id | BIGINT FK → skills | |

**Indexes:**
- `INDEX (skill_id, candidate_id)`: covering index for the skills filter; also serves the `skill_id` foreign key.
- `INDEX (candidate_id)`: created automatically by InnoDB for the foreign key. Used to read a candidate's current skills and delete removed ones during an update, and when a candidate is deleted.
- No unique constraint on the pair; duplicates are prevented in the application.

**Limits:** at most **15 skills** per candidate and 50 characters per skill name. The skill limit is an application setting and will be raised after a scalability check.

**Why `candidates.skills` is VARCHAR(10000):** the column is sized well beyond today's limit so that raising the limit later needs no migration. It holds about 475 ids even at the longest possible id length. A VARCHAR only uses the space its value needs, so the headroom costs no storage. The column uses the `ascii` character set because it only ever contains digits, commas and brackets. That makes it count as 10,000 bytes towards MySQL's 65,535-byte row limit; in utf8mb4 it would count as 40,000 bytes and leave little room for future columns.

## Sample data: one candidate

The data below is fictitious.

**candidates**

| Column | Value |
|---|---|
| id | 1001 |
| uuid | `0193f2a4-7c1e-7b3a-9f2d-4e5a6b7c8d9e` |
| first_name | Priya |
| last_name | Raman |
| email | priya.raman@example.com |
| mobile_no | +919800000001 |
| photo_key | candidates/0193f2a4-7c1e-7b3a-9f2d-4e5a6b7c8d9e/photo/a81f.jpg |
| address | 12, Example Street, Velachery |
| city | Chennai |
| country | IN |
| skills | `[7,12,45]` |
| summary | Backend engineer with 5 years of experience in Java and Spring. |
| current_title | Senior Software Engineer |
| current_company | Example Tech |
| total_experience_months | 62 |
| notice_period_days | 60 |
| status | ACTIVE |
| current_ctc_amount / _currency / _duration | 1800000 / INR / year |
| expected_ctc_amount / _currency / _duration | 2400000 / INR / year |
| linkedin_url | https://www.linkedin.com/in/priya-raman-example |
| created_time | 1797494077502 |
| modified_time | 1797580477502 |
| version | 3 |

**skills** (rows referenced by this candidate)

| id | name |
|---|---|
| 7 | java |
| 12 | spring boot |
| 45 | mysql |

**candidate_skills**

| id | candidate_id | skill_id |
|---|---|---|
| 5001 | 1001 | 7 |
| 5002 | 1001 | 12 |
| 5003 | 1001 | 45 |

## Write path (one transaction)

The client sends skill **ids**. On update it sends only the changes, so rows for unchanged skills are never touched.

**Create** (`"skills": [{"id": 7}, {"id": 12}]`):
1. Deduplicate the ids, check each one exists in the skills cache, and check there are at most 15.
2. Insert the candidate row, including the `skills` id array.
3. Batch-insert one `candidate_skills` row per skill.

**Update** (`"skills": [{"id": 52}, {"id": 45, "_delete": null}]`):
1. Split the request into ids to **add** and ids to **remove**. Check every id exists in the skills cache and that no id is in both lists.
2. Update the candidate row with a version check:
   `UPDATE candidates SET …, modified_time = ?, version = version + 1 WHERE id = ? AND version = ?`.
   If 0 rows are updated, someone else changed the candidate first: roll back and return `CONFLICT`. This statement also locks the candidate row, so concurrent updates to the same candidate are serialised.
3. Read the **current set** from the mapping table, the source of truth:
   `SELECT skill_id FROM candidate_skills WHERE candidate_id = ?` (uses the `candidate_id` index).
4. Work out what really changes:
   - **to insert** = add − current. A skill that is already associated is ignored. This is also what prevents duplicate rows, since the table has no unique constraint on the pair.
   - **to delete** = remove ∩ current. Removing a skill the candidate doesn't have is ignored.
   - **new set** = current + to insert − to delete. If it has more than 15 skills, roll back and return `LIMIT_EXCEEDED`.
5. Batch `INSERT INTO candidate_skills (candidate_id, skill_id) VALUES …` and `DELETE FROM candidate_skills WHERE candidate_id = ? AND skill_id IN (…)`, skipping either when its set is empty.
6. Write the new set to `candidates.skills`.

Example: current `{7, 12, 45}`, request adds `52` and removes `45` → insert `52`, delete `45`, leave `7` and `12` alone; `candidates.skills` becomes `[7,12,52]`.

**Why changes only, instead of delete-all and re-insert:**
- Fewer row writes and index updates: a typical edit changes one or two skills, not the whole list.
- Smaller transactions and binlog. A future change-data-capture pipeline sees only real changes, not a delete-and-insert of every skill.
- Mapping row ids stay stable for unchanged skills.

**Tradeoff:** one indexed read (step 3) per update that includes skills. The current set could be read from `candidates.skills` instead, saving that query, but that column is a copy. Reading the mapping table keeps the result correct even if the copy ever drifts.

## Read path (one SQL statement)

```sql
SELECT c.* FROM candidates c
WHERE <criteria>
  -- a skills criterion compiles to:
  -- c.id IN (SELECT candidate_id FROM candidate_skills WHERE skill_id IN (...))
ORDER BY c.modified_time DESC, c.id DESC
LIMIT ? OFFSET ?
```

Skill ids in `candidates.skills` are mapped to names from the cache. The list API needs no join and no second query.

### Sample: list query with filters

**Request**

`GET /recruitcrm/v1/candidates?filters=<URL-encoded JSON below>&page=2&per_page=20`

```json
{
  "criteria": {
    "group": [
      { "field": { "api_name": "skills" }, "comparator": "equal", "value": 7 },
      { "field": { "api_name": "skills" }, "comparator": "equal", "value": 12 },
      { "field": { "api_name": "city" }, "comparator": "in", "value": ["Chennai", "Bengaluru"] },
      { "field": { "api_name": "total_experience_months" }, "comparator": "between", "value": [24, 72] },
      { "field": { "api_name": "expected_ctc_currency" }, "comparator": "equal", "value": "INR" },
      { "field": { "api_name": "expected_ctc_duration" }, "comparator": "equal", "value": "year" },
      { "field": { "api_name": "expected_ctc_amount" }, "comparator": "less_equal", "value": 2500000 }
    ],
    "group_operator": "and"
  }
}
```

**Before SQL (in the app)**
- Parse the filter JSON and check each `api_name`, comparator and value type against the allow-list.
- Check each skill value against the skills cache. A number is a skill id and is used as it is (7 and 12 here). A string is a skill name and is resolved to its id from the cache. No DB call.
- `OFFSET = (page − 1) × per_page = 20`; `LIMIT = per_page + 1 = 21`. The extra row decides `more_records`.

**Generated SQL** (every value is a bound parameter)

```sql
SELECT c.uuid, c.first_name, c.last_name, c.email, c.mobile_no, c.photo_key,
       c.address, c.city, c.country, c.skills, c.summary,
       c.current_title, c.current_company, c.total_experience_months,
       c.notice_period_days, c.status,
       c.current_ctc_amount,  c.current_ctc_currency,  c.current_ctc_duration,
       c.expected_ctc_amount, c.expected_ctc_currency, c.expected_ctc_duration,
       c.linkedin_url, c.created_time, c.modified_time, c.version
FROM candidates c
WHERE c.id IN (SELECT cs.candidate_id FROM candidate_skills cs WHERE cs.skill_id = ?)  -- 7  (java)
  AND c.id IN (SELECT cs.candidate_id FROM candidate_skills cs WHERE cs.skill_id = ?)  -- 12 (spring boot)
  AND c.city IN (?, ?)                                                                  -- 'Chennai', 'Bengaluru'
  AND c.total_experience_months BETWEEN ? AND ?                                         -- 24, 72
  AND c.expected_ctc_currency = ?                                                       -- 'INR'
  AND c.expected_ctc_duration = ?                                                       -- 'year'
  AND c.expected_ctc_amount <= ?                                                        -- 2500000
ORDER BY c.modified_time DESC, c.id DESC
LIMIT ? OFFSET ?                                                                        -- 21, 20
```

The server does no CTC currency or duration conversion: CTC conditions compare stored values as they are. To include candidates who quoted monthly, the client adds an `or` branch with a monthly condition.

**How each filter condition compiles**

| Condition (`api_name` · `comparator` · `value`) | SQL condition |
|---|---|
| skills · equal · `7` (or `"java"`) | `c.id IN (SELECT candidate_id FROM candidate_skills WHERE skill_id = ?)` |
| skills · in · `[7, 31]` (any of them) | `c.id IN (SELECT candidate_id FROM candidate_skills WHERE skill_id IN (?, ?))` |
| Has all of them | An `and` group with one skills · equal condition per skill → one `IN (…)` per skill, joined with `AND` |
| skills · not_equal · `7` | `c.id NOT IN (SELECT candidate_id FROM candidate_skills WHERE skill_id = ?)` |
| city · equal · `"Chennai"` | `c.city = ?` (case-insensitive through the collation) |
| first_name · starts_with · `"pri"` | `c.first_name LIKE ?` with `'pri%'`, after escaping `%` and `_` in the value |
| status · in · `["ACTIVE","PLACED"]` | `c.status IN (?, ?)` |
| expected_ctc_amount · between · `[a, b]` | `c.expected_ctc_amount BETWEEN ? AND ?` |
| A group | Its conditions wrapped in `( … AND … )` or `( … OR … )` per `group_operator`; nested groups nest the brackets |
| No `filters` | No `WHERE`; only `ORDER BY … LIMIT … OFFSET` |

**Building the response**
- If 21 rows came back, return 20 and set `more_records: true`; otherwise `false`.
- `c.skills` (`[7,12]`) → `[{"id": 7, "name": "java"}, {"id": 12, "name": "spring boot"}]`: the ids come from the column and the names from the cache.
- `uuid` → `id`; the CTC columns → `current_ctc` / `expected_ctc` objects.
- `created_time` / `modified_time` (epoch millis) → ISO 8601 in the DC time zone, e.g. `1797494077502` → `2026-12-17T13:24:37+05:30`. Time values in filters are converted the other way before they are bound.
- If no rows came back, the API returns 204 with no body.

**How MySQL runs it**
- Each top-level skills `IN (SELECT …)` joined with `AND` becomes a semijoin that reads only the `(skill_id, candidate_id)` index. If the skills filter is the narrowest condition, MySQL starts from it and looks up each matching candidate by primary key.
- The remaining conditions are checked on those rows. City, experience and CTC have no index in the current version; filter indexes will follow the observed access pattern.
- There is no sort index in the current version, so MySQL sorts every matching row to find the top 21. With no filters, that means scanning and sorting the whole table. The future `INDEX (modified_time, id)` would return rows already in order and stop after 21.
- `OR` across different fields limits index use, and inside an `OR` the skills subquery runs once per candidate row.

### Sample: search query

**Request:** `GET /recruitcrm/v1/candidates/search?word=priya%20java&page=1&per_page=20`

**Before SQL (in the app)**
- Split `word` into terms: `priya`, `java`. Escape `%`, `_` and `\` in each term and wrap it as `%term%`.
- For each term, find the system skills whose name contains it, from the skills cache: `java` → ids 7 (`java`) and 31 (`javascript`); `priya` → none. No DB call.

**Generated SQL:** one bracketed group per term, joined with `AND`. Inside a group, the fields are joined with `OR`.

```sql
SELECT c.* FROM candidates c
WHERE (   c.first_name LIKE ? OR c.last_name LIKE ? OR c.email LIKE ? OR c.mobile_no LIKE ?
       OR c.current_title LIKE ? OR c.current_company LIKE ? OR c.summary LIKE ? )      -- '%priya%'
  AND (   c.first_name LIKE ? OR c.last_name LIKE ? OR c.email LIKE ? OR c.mobile_no LIKE ?
       OR c.current_title LIKE ? OR c.current_company LIKE ? OR c.summary LIKE ?        -- '%java%'
       OR c.id IN (SELECT cs.candidate_id FROM candidate_skills cs WHERE cs.skill_id IN (?, ?)) )  -- 7, 31
  -- AND <filter conditions>, when `filters` is sent
ORDER BY c.modified_time DESC, c.id DESC
LIMIT ? OFFSET ?                                                                         -- 21, 0
```

**How MySQL runs it**
- A pattern that starts with `%` can't use a B-tree index, so MySQL reads every candidate row and tests the patterns on each one. The cost grows with the number of candidates.
- When `filters` is sent and one of its conditions can use an index, MySQL narrows the rows with that first and tests the patterns on what is left.
- The skills part is a subquery inside an `OR`, so it runs as an index lookup per candidate row rather than as a semijoin.
- This is accepted for the current version. The scaling path is a `FULLTEXT` index and then a search engine (see [scaling.md](../scaling.md)).

## work_experience

| Column | Type | Rules |
|---|---|---|
| id | BIGINT PK AUTO_INCREMENT | |
| uuid | CHAR(36) UNIQUE | Public id |
| candidate_id | BIGINT FK → candidates, `ON DELETE CASCADE` | |
| company_name | VARCHAR(256) NOT NULL | Length and printable characters only |
| job_title | VARCHAR(256) NOT NULL | Same rule, so "C++ Developer" and "R&D Lead" are valid |
| location | VARCHAR(256) | |
| job_type | VARCHAR(20) | `onsite` / `remote` / `hybrid` |
| work_summary | VARCHAR(2500) | |
| start_date | BIGINT NOT NULL | Epoch millis; not in the future |
| end_date | BIGINT NULL | Epoch millis; on or after `start_date` |
| work_status | VARCHAR(20) | `ON_GOING` (requires `end_date` empty) / `COMPLETED` (requires `end_date` set) |
| created_time, modified_time | BIGINT | Epoch millis, set by the app |

## education_details

| Column | Type | Rules |
|---|---|---|
| id | BIGINT PK AUTO_INCREMENT | |
| uuid | CHAR(36) UNIQUE | Public id |
| candidate_id | BIGINT FK → candidates, `ON DELETE CASCADE` | |
| institute_name | VARCHAR(256) NOT NULL | Length and printable characters only |
| department | VARCHAR(256) | |
| degree | VARCHAR(256) NOT NULL | |
| degree_type | VARCHAR(20) | `diploma` / `bachelor` / `master` / `doctorate` |
| start_date | BIGINT NOT NULL | Epoch millis; not in the future |
| end_date | BIGINT NULL | Epoch millis; on or after `start_date` |
| education_status | VARCHAR(20) | `ON_GOING` / `COMPLETED`, same rule as `work_status` |
| created_time, modified_time | BIGINT | Epoch millis, set by the app |

## Rules for both child tables

- **Dates are epoch millis in UTC.** A date is stored as midnight UTC of that day.
- **Month precision:** the API sends and returns periods as a month and a year (`start_period`, `end_period`). The server stores the **first day of the month** for `start_date` and the **last day of the month** for `end_date`. For example, June 2021 to March 2024 is stored as 1 June 2021 and 31 March 2024. On read, the month and year are taken from the stored value in UTC, so they never shift with the DC time zone.
- **Overlap is allowed**, so more than one row can be `ON_GOING`.
- **At most 50 rows** of each kind per candidate. An add first locks the candidate row (the `modified_time` / `version` update), then counts the existing rows, so concurrent adds can't exceed the limit.
- **Ownership:** a single entry is always read, updated or deleted with `WHERE uuid = ? AND candidate_id = ?`, never by its own id alone.
- **Any write** to a child row also updates the candidate's `modified_time` and `version`.
- **Indexes:** the keys, plus the index InnoDB creates for the `candidate_id` foreign key.

## Deleting a candidate

The foreign keys from `candidate_skills`, `work_experience` and `education_details` use `ON DELETE CASCADE`, so deleting the candidate row removes its child rows in the same statement.
