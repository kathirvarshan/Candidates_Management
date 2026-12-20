# Candidates Module: API

> **Status:** agreed for the endpoints below. Authentication is not designed yet (see [Not covered yet](#not-covered-yet)).
> DB design: [db-design.md](db-design.md).
> Machine-readable spec: [openapi.yaml](openapi.yaml) (OpenAPI 3.0).

## Conventions

| Item | Convention |
|---|---|
| Base URL | `/recruitcrm/v1` |
| Format | JSON, UTF-8, `snake_case` field names |
| Record id | `id` in the API is the candidate's **UUID**. The internal numeric id is never exposed |
| Timestamps | ISO 8601 with offset, in the data centre's time zone, e.g. `2026-12-17T13:24:37+05:30` for an India DC. The DB stores epoch millis; the API layer converts in both directions |
| Envelope | Request and response bodies wrap records in a `candidates` array |
| Write results | One result object per record: `code`, `details`, `message`, `status` |

## Endpoints

| Method | URL | Purpose |
|---|---|---|
| POST | `/recruitcrm/v1/candidates` | Create one or more candidates (max 5 per request) |
| GET | `/recruitcrm/v1/candidates` | List candidates, with filters and pagination |
| GET | `/recruitcrm/v1/candidates/{id}` | Get one candidate |
| PATCH | `/recruitcrm/v1/candidates/{id}` | Update one candidate (partial update) |
| DELETE | `/recruitcrm/v1/candidates/{id}` | Delete one candidate |
| GET | `/recruitcrm/v1/candidates/search` | Free-text search across candidate fields |
| GET | `/recruitcrm/v1/skills` | List the system skills, to learn their ids |
| POST | `/recruitcrm/v1/candidates/{id}/work_experience` | Add work experience entries (max 5 per request) |
| GET | `/recruitcrm/v1/candidates/{id}/work_experience` | List a candidate's work experience |
| GET | `/recruitcrm/v1/candidates/{id}/work_experience/{entry_id}` | Get one entry |
| PATCH | `/recruitcrm/v1/candidates/{id}/work_experience/{entry_id}` | Update one entry |
| DELETE | `/recruitcrm/v1/candidates/{id}/work_experience/{entry_id}` | Delete one entry |
| POST, GET, PATCH, DELETE | `/recruitcrm/v1/candidates/{id}/education_details[/{entry_id}]` | The same five endpoints for education |

## Candidate model

| Field | Type | Required on create | Editable | Rules |
|---|---|---|---|---|
| id | string (UUID) | — (read-only) | No | |
| first_name | string | Yes | Yes | 1–100 chars; Unicode letters, space, `'`, `-`, `.` |
| last_name | string | No | Yes | Up to 100 chars; same rule |
| email | string | Yes | **No** | Valid email, up to 254 chars, unique |
| mobile_no | string | No | **No** | E.164, e.g. `+919800000001` (spaces and dashes are stripped) |
| photo | string | No | Yes | S3 object key under the configured bucket and prefix |
| address | string | No | Yes | Up to 250 chars |
| city | string | No | Yes | Up to 100 chars |
| country | string | No | Yes | ISO-3166 alpha-2, e.g. `IN` |
| skills | object[] | No | Yes | Requests send skill ids: `{"id": 7}`. Responses return `{"id": 7, "name": "java"}`. Only system skills can be used (see [Skills](#8-skills)); a candidate can have at most 15 |
| summary | string | No | Yes | Up to 2500 chars |
| current_title | string | No | Yes | Up to 256 chars |
| current_company | string | No | Yes | Up to 256 chars |
| total_experience_months | integer | No | Yes | ≥ 0 |
| notice_period_days | integer | No | Yes | ≥ 0 |
| status | string | No (default `ACTIVE`) | Yes | `ACTIVE`, `PLACED`, `BLACKLISTED` |
| current_ctc | object | No | Yes | `{amount, currency, duration}`, see below |
| expected_ctc | object | No | Yes | Same shape |
| linkedin_url | string | No | Yes | Must start with `https://www.linkedin.com/`; anything may follow; up to 250 chars |
| created_time | string (ISO 8601) | — (read-only) | No | DC time zone |
| modified_time | string (ISO 8601) | — (read-only) | No | DC time zone |
| version | integer | — (read-only) | No | Must be sent back on update |

**CTC object:**
- `amount`: integer ≥ 0, in whole currency units.
- `currency`: ISO-4217 code. Defaults to the data centre's local currency when omitted.
- `duration`: `day`, `month` or `year`. Defaults to `year`.

The API accepts any currency. The UI uses only the local currency.

---

## 1. Create candidates

`POST /recruitcrm/v1/candidates`

**Request**
```json
{
  "candidates": [
    {
      "first_name": "Priya",
      "last_name": "Raman",
      "email": "priya.raman@example.com",
      "mobile_no": "+91 98000 00001",
      "photo": "candidates/uploads/a81f.jpg",
      "address": "12, Example Street, Velachery",
      "city": "Chennai",
      "country": "IN",
      "skills": [{ "id": 7 }, { "id": 12 }, { "id": 45 }],
      "summary": "Backend engineer with 5 years of experience in Java and Spring.",
      "current_title": "Senior Software Engineer",
      "current_company": "Example Tech",
      "total_experience_months": 62,
      "notice_period_days": 60,
      "current_ctc": { "amount": 1800000, "currency": "INR", "duration": "year" },
      "expected_ctc": { "amount": 2400000, "currency": "INR", "duration": "year" },
      "linkedin_url": "https://www.linkedin.com/in/priya-raman-example"
    }
  ]
}
```

A request can hold at most **5 candidates**; more returns `LIMIT_EXCEEDED`. The limit is a server setting and can be raised later.

**Response:** one result per input record, in the same order.

| HTTP status | When |
|---|---|
| 201 Created | Every record was created |
| 207 Multi-Status | Some records were created and some failed |
| 400 Bad Request | Every record failed, or the body is malformed |

```json
{
  "candidates": [
    {
      "code": "SUCCESS",
      "details": {
        "id": "0193f2a4-7c1e-7b3a-9f2d-4e5a6b7c8d9e",
        "created_time": "2026-12-17T13:24:37+05:30",
        "modified_time": "2026-12-17T13:24:37+05:30"
      },
      "message": "candidate created",
      "status": "success"
    }
  ]
}
```

Each record is created in its own transaction, so one invalid record does not block the others.

## 2. Get one candidate

`GET /recruitcrm/v1/candidates/{id}`

| Query parameter | Type | Default | Rules |
|---|---|---|---|
| `include_inner_details` | string | — | Comma-separated list of inner details to include: `$.work_experience`, `$.education_details`. Any other value returns `INVALID_DATA` |

By default the response holds only the candidate's own fields. With `include_inner_details=$.work_experience,$.education_details`, the candidate object also carries a `work_experience` and an `education_details` array (empty when the candidate has none), in the shape described in sections 6 and 7. Each one requested costs one extra indexed query. The parameter is not supported on the list API.

**Response: 200 OK**
```json
{
  "candidates": [
    {
      "id": "0193f2a4-7c1e-7b3a-9f2d-4e5a6b7c8d9e",
      "first_name": "Priya",
      "last_name": "Raman",
      "email": "priya.raman@example.com",
      "mobile_no": "+919800000001",
      "photo": "candidates/0193f2a4-7c1e-7b3a-9f2d-4e5a6b7c8d9e/photo/a81f.jpg",
      "address": "12, Example Street, Velachery",
      "city": "Chennai",
      "country": "IN",
      "skills": [
        { "id": 7, "name": "java" },
        { "id": 12, "name": "spring boot" },
        { "id": 45, "name": "mysql" }
      ],
      "summary": "Backend engineer with 5 years of experience in Java and Spring.",
      "current_title": "Senior Software Engineer",
      "current_company": "Example Tech",
      "total_experience_months": 62,
      "notice_period_days": 60,
      "status": "ACTIVE",
      "current_ctc": { "amount": 1800000, "currency": "INR", "duration": "year" },
      "expected_ctc": { "amount": 2400000, "currency": "INR", "duration": "year" },
      "linkedin_url": "https://www.linkedin.com/in/priya-raman-example",
      "created_time": "2026-12-17T13:24:37+05:30",
      "modified_time": "2026-12-18T13:24:37+05:30",
      "version": 3
    }
  ]
}
```

When no candidate has the given id, including an id that is not a valid UUID, the response is **204 No Content** with no body.

## 3. List and filter candidates

`GET /recruitcrm/v1/candidates`

| Query parameter | Type | Default | Rules |
|---|---|---|---|
| `filters` | string (JSON, URL-encoded) | — | `{"criteria": …}` object, see [Filter format](#filter-format) |
| `page` | integer | 1 | ≥ 1 |
| `per_page` | integer | 20 | 1–50, validated by the server; a larger value returns `INVALID_DATA` |

- Results are always sorted by `modified_time DESC`, then `id DESC`.
- Pagination is offset-based, so any page can be requested directly. Deep pages get slower, because the server reads and discards every row before them. Keyset (page-token) pagination is the planned scalable replacement.
- No total count is computed. `more_records` tells the client whether another page exists.

**Example:** candidates with the Java skill (id 7) in Chennai

`GET /recruitcrm/v1/candidates?filters=<URL-encoded JSON>&page=1&per_page=20`

with `filters` set to:

```json
{"criteria":{"group":[{"field":{"api_name":"skills"},"comparator":"equal","value":7},{"field":{"api_name":"city"},"comparator":"equal","value":"Chennai"}],"group_operator":"and"}}
```

**Response: 200 OK**
```json
{
  "candidates": [
    { "id": "0193f2a4-7c1e-7b3a-9f2d-4e5a6b7c8d9e", "first_name": "Priya", "...": "same fields as Get one candidate" }
  ],
  "info": {
    "page": 1,
    "per_page": 20,
    "count": 1,
    "more_records": false
  }
}
```

When there are no candidates, or none match the filter, the response is **204 No Content** with no body. The same applies to a page beyond the last one.

### Filter format

The `filters` value is a JSON object with one `criteria` key. The criteria is either a single **condition** or a **group** of conditions.

**Single field (one condition)**
```json
{
  "criteria": {
    "field": { "api_name": "modified_time" },
    "comparator": "between",
    "value": ["2026-12-17T13:24:37+05:30", "2026-12-18T13:24:37+05:30"]
  }
}
```

**Multiple fields (a group)**
```json
{
  "criteria": {
    "group": [
      { "field": { "api_name": "modified_time" }, "comparator": "between", "value": ["2026-12-17T13:24:37+05:30", "2026-12-18T13:24:37+05:30"] },
      { "field": { "api_name": "status" }, "comparator": "equal", "value": "ACTIVE" }
    ],
    "group_operator": "and"
  }
}
```

**Rules**

| Element | Rule |
|---|---|
| Condition | `field.api_name` (a filterable field below), `comparator`, `value` |
| Group | `group`: an array of 2 or more conditions or nested groups; `group_operator`: `and` or `or` |
| Nesting | Groups can contain groups, e.g. `(A and B) or C` |
| Types | Numbers for numeric fields; ISO 8601 strings for `created_time` / `modified_time`, as in the responses (if the offset is omitted, the DC time zone is assumed); strings otherwise |
| Limits | At most 10 conditions in total and 5 levels of nesting; the `filters` value may be up to 4000 characters |
| Matching | Text comparisons are case-insensitive |

| Comparator | Meaning |
|---|---|
| `equal` / `not_equal` | Exact match / no match |
| `in` | Matches any value in the array |
| `starts_with` | Prefix match (text fields) |
| `greater_than`, `greater_equal`, `less_than`, `less_equal` | Numeric and time comparisons |
| `between` | Inclusive range: `[lower, upper]` |

**Filterable fields and the comparators they allow:**

| `api_name` | Comparators |
|---|---|
| first_name, last_name | equal, not_equal, starts_with |
| email | equal, starts_with |
| city, current_title, current_company | equal, not_equal, in, starts_with |
| country, status | equal, not_equal, in |
| skills | equal (candidate has the skill), not_equal (does not have it), in (has any of them). The value is a skill **id** (a number, e.g. `7`) or a skill **name** (a string, e.g. `"java"`); an id or name that isn't a system skill returns `INVALID_QUERY`. For "has all of them", use an `and` group with one `equal` condition per skill |
| total_experience_months, notice_period_days | equal, greater_than, greater_equal, less_than, less_equal, between |
| current_ctc_amount, expected_ctc_amount | equal, greater_than, greater_equal, less_than, less_equal, between |
| current_ctc_currency, expected_ctc_currency | equal, in |
| current_ctc_duration, expected_ctc_duration | equal, in |
| created_time, modified_time | greater_than, less_than, between |

**CTC filters: the server does no conversion.** Amounts are compared exactly as stored. To match across currencies or durations, the client sends that logic in the criteria. For example, "expected CTC up to ₹25L per year, including candidates who quoted monthly":

```json
{
  "criteria": {
    "group": [
      {
        "group": [
          { "field": { "api_name": "expected_ctc_currency" }, "comparator": "equal", "value": "INR" },
          { "field": { "api_name": "expected_ctc_duration" }, "comparator": "equal", "value": "year" },
          { "field": { "api_name": "expected_ctc_amount" }, "comparator": "less_equal", "value": 2500000 }
        ],
        "group_operator": "and"
      },
      {
        "group": [
          { "field": { "api_name": "expected_ctc_currency" }, "comparator": "equal", "value": "INR" },
          { "field": { "api_name": "expected_ctc_duration" }, "comparator": "equal", "value": "month" },
          { "field": { "api_name": "expected_ctc_amount" }, "comparator": "less_equal", "value": 208333 }
        ],
        "group_operator": "and"
      }
    ],
    "group_operator": "or"
  }
}
```

**Comparator and value must be consistent.** The shape of `value` is fixed by the comparator:

| Comparator | `value` must be |
|---|---|
| `equal`, `not_equal`, `starts_with`, `greater_than`, `greater_equal`, `less_than`, `less_equal` | A single value, not an array |
| `in` | An array of 1–50 values |
| `between` | An array of exactly 2 values, `[lower, upper]`, with lower ≤ upper |

Each value must also match the field's type (a number for `notice_period_days`, an ISO 8601 time for `modified_time`, and so on).

**Filter errors** all return **400 `INVALID_QUERY`**, with `path` pointing at the failing element:

| Problem | `details` |
|---|---|
| A comparator the field does not support, or an unknown comparator | `path`, `comparator`, `supported_comparators` (the list for that field) |
| `value` shape doesn't match the comparator | `path`, `comparator`, `expected` (e.g. "an array of exactly 2 values") |
| `value` type doesn't match the field | `path`, `expected` (e.g. "a number") |
| Unknown `api_name` | `path`, `reason` |
| Malformed JSON or structure | `reason` |

```json
{
  "code": "INVALID_QUERY",
  "details": {
    "path": "criteria.group[0].comparator",
    "api_name": "city",
    "comparator": "greater_than",
    "supported_comparators": ["equal", "not_equal", "in", "starts_with"]
  },
  "message": "unsupported comparator",
  "status": "error"
}
```

```json
{
  "code": "INVALID_QUERY",
  "details": {
    "path": "criteria.value",
    "comparator": "between",
    "expected": "an array of exactly 2 values"
  },
  "message": "comparator and value do not match",
  "status": "error"
}
```

Values are always sent to the DB as bound parameters, never inserted into the SQL text.

## 4. Update a candidate

`PATCH /recruitcrm/v1/candidates/{id}`

- Only the fields present in the body are changed. Sending a field as `null` clears it, except fields that are required.
- `version` is mandatory. If it doesn't match the stored version, the request fails with **409 `CONFLICT`**, meaning someone else updated the candidate first.
- `email`, `mobile_no` and the read-only fields cannot be sent. Doing so returns **400 `NOT_ALLOWED`**.
- `skills` carries only the **changes**, never the full list:
  - `{ "id": 52 }` associates skill 52 with the candidate.
  - `{ "id": 45, "_delete": null }` removes skill 45 from the candidate.
  - Skills that are already associated don't need to be sent, and they stay as they are. Sending one again is ignored, as is removing a skill the candidate doesn't have.
  - An id that isn't a system skill, or the same id sent both to add and to remove, returns `INVALID_DATA`.
  - The candidate may have at most 15 skills after the change; otherwise the request fails with `LIMIT_EXCEEDED`.

**Request**
```json
{
  "candidates": [
    {
      "version": 3,
      "current_title": "Lead Software Engineer",
      "skills": [{ "id": 52 }, { "id": 45, "_delete": null }],
      "notice_period_days": 30
    }
  ]
}
```

**Response: 200 OK**
```json
{
  "candidates": [
    {
      "code": "SUCCESS",
      "details": {
        "id": "0193f2a4-7c1e-7b3a-9f2d-4e5a6b7c8d9e",
        "modified_time": "2026-12-19T13:24:37+05:30",
        "version": 4
      },
      "message": "candidate updated",
      "status": "success"
    }
  ]
}
```

## 5. Delete a candidate

`DELETE /recruitcrm/v1/candidates/{id}`

Deletes the candidate permanently, with their skills, work experience and education.

**Response: 200 OK**
```json
{
  "candidates": [
    {
      "code": "SUCCESS",
      "details": { "id": "0193f2a4-7c1e-7b3a-9f2d-4e5a6b7c8d9e" },
      "message": "candidate deleted",
      "status": "success"
    }
  ]
}
```

## 6. Work experience

A candidate's work experience entries are managed through their own endpoints. They can't be sent in the candidate create or update request.

**Entry model**

| Field | Type | Required on create | Rules |
|---|---|---|---|
| id | string (UUID) | — (read-only) | |
| company_name | string | Yes | 1–256 chars |
| job_title | string | Yes | 1–256 chars |
| location | string | No | Up to 256 chars |
| job_type | string | No | `onsite`, `remote`, `hybrid` |
| work_summary | string | No | Up to 2500 chars |
| start_period | object | Yes | `{month, year}`; not after the current month |
| end_period | object | When `work_status` is `COMPLETED` | `{month, year}`; not before `start_period` |
| work_status | string | **Yes** | `ON_GOING` (no `end_period` allowed) or `COMPLETED` (`end_period` required) |
| created_time, modified_time | string (ISO 8601) | — (read-only) | DC time zone |

**Period object:** `month` is 1–12 and `year` is a four-digit year, e.g. `{"month": 6, "year": 2021}` for June 2021. The API works at month precision only. The server stores the first day of the month for `start_period` and the last day of the month for `end_period`.

**Rules**
- `work_status` must always be sent on create, and it must agree with `end_period`. A mismatch returns `INVALID_DATA`.
- Overlapping entries are allowed, so more than one entry can be `ON_GOING`.
- **Limit check:** a candidate can have at most **50** work experience entries. On add, the server counts the candidate's existing entries, and if existing plus new would exceed 50 the request fails with `LIMIT_EXCEEDED` and nothing is added. An update changes one existing entry, so it never changes the count.
- **Ownership check:** on get, update and delete of one entry, the entry must belong to the candidate in the URL. The server looks the entry up by both ids together. An entry id that exists under a different candidate is treated exactly like one that doesn't exist (404 `INVALID_DATA` on update and delete, 204 on get), so the response never reveals that the entry exists elsewhere.
- Entries have no `version`. Two updates to the same entry are applied in order, and the last one wins.
- Every write also updates the candidate's `modified_time` and `version`. The write result returns the new `candidate_version`, so the client can keep editing the candidate without re-reading it.

### Add entries

`POST /recruitcrm/v1/candidates/{id}/work_experience` (max 5 per request)

```json
{
  "work_experience": [
    {
      "company_name": "Example Tech",
      "job_title": "Senior Software Engineer",
      "location": "Chennai",
      "job_type": "hybrid",
      "work_summary": "Built the order processing services.",
      "start_period": { "month": 6, "year": 2021 },
      "work_status": "ON_GOING"
    },
    {
      "company_name": "Sample Systems",
      "job_title": "Software Engineer",
      "start_period": { "month": 7, "year": 2018 },
      "end_period": { "month": 5, "year": 2021 },
      "work_status": "COMPLETED"
    }
  ]
}
```

**Response: 201 Created** (207 when some entries fail, 400 when all fail; 404 `INVALID_DATA` when the candidate doesn't exist)

```json
{
  "work_experience": [
    {
      "code": "SUCCESS",
      "details": {
        "id": "0193f2b1-22aa-7c10-8e4f-1a2b3c4d5e6f",
        "created_time": "2026-12-19T13:24:37+05:30",
        "modified_time": "2026-12-19T13:24:37+05:30",
        "candidate_version": 5
      },
      "message": "work experience added",
      "status": "success"
    },
    { "code": "SUCCESS", "details": { "id": "0193f2b1-22ab-7d21-9a5b-2b3c4d5e6f70", "candidate_version": 6 }, "message": "work experience added", "status": "success" }
  ]
}
```

### List entries

`GET /recruitcrm/v1/candidates/{id}/work_experience`

Returns every entry, newest `start_period` first. There is no pagination, because a candidate has at most 50.

**Response: 200 OK**

```json
{
  "work_experience": [
    {
      "id": "0193f2b1-22aa-7c10-8e4f-1a2b3c4d5e6f",
      "company_name": "Example Tech",
      "job_title": "Senior Software Engineer",
      "location": "Chennai",
      "job_type": "hybrid",
      "work_summary": "Built the order processing services.",
      "start_period": { "month": 6, "year": 2021 },
      "end_period": null,
      "work_status": "ON_GOING",
      "created_time": "2026-12-19T13:24:37+05:30",
      "modified_time": "2026-12-19T13:24:37+05:30"
    }
  ]
}
```

**204 No Content** when the candidate has no entries or the candidate doesn't exist.

### Get, update and delete one entry

| Method and URL | Behaviour |
|---|---|
| `GET …/work_experience/{entry_id}` | 200 with one entry in the `work_experience` array; 204 when the entry or candidate doesn't exist |
| `PATCH …/work_experience/{entry_id}` | Partial update; body is a `work_experience` array with one object. The result after the change must still satisfy the `work_status` / `end_period` rule. To reopen an entry, send `"work_status": "ON_GOING"` and `"end_period": null`. 404 `INVALID_DATA` when the entry or candidate doesn't exist |
| `DELETE …/work_experience/{entry_id}` | Deletes the entry; 404 `INVALID_DATA` when it doesn't exist |

Update and delete return the same result shape as add, with `code`, `details` (`id`, `modified_time`, `candidate_version`), `message` and `status`.

## 7. Education details

The endpoints, limits and rules, including the 50-entry limit check and the ownership check, are the same as for work experience, under `/recruitcrm/v1/candidates/{id}/education_details`, with bodies wrapped in an `education_details` array.

**Entry model**

| Field | Type | Required on create | Rules |
|---|---|---|---|
| id | string (UUID) | — (read-only) | |
| institute_name | string | Yes | 1–256 chars |
| department | string | No | Up to 256 chars |
| degree | string | Yes | 1–256 chars |
| degree_type | string | No | `diploma`, `bachelor`, `master`, `doctorate` |
| start_period | object | Yes | `{month, year}`; not after the current month |
| end_period | object | When `education_status` is `COMPLETED` | `{month, year}`; not before `start_period` |
| education_status | string | **Yes** | `ON_GOING` (no `end_period` allowed) or `COMPLETED` (`end_period` required) |
| created_time, modified_time | string (ISO 8601) | — (read-only) | DC time zone |

```json
{
  "education_details": [
    {
      "institute_name": "Example Institute of Technology",
      "department": "Computer Science",
      "degree": "B.E.",
      "degree_type": "bachelor",
      "start_period": { "month": 8, "year": 2014 },
      "end_period": { "month": 5, "year": 2018 },
      "education_status": "COMPLETED"
    }
  ]
}
```

## 8. Skills

Skills are a fixed, system-defined list. There is no API to create, rename or delete a skill. Clients read the list to learn each skill's id, then use the ids in candidate requests.

`GET /recruitcrm/v1/skills`

| Query parameter | Type | Default | Rules |
|---|---|---|---|
| `name` | string | — | Returns only skills whose name starts with this text (case-insensitive), 1–50 chars |
| `page` | integer | 1 | ≥ 1 |
| `per_page` | integer | 20 | 1–50 |

**Response: 200 OK**, sorted by name

```json
{
  "skills": [
    { "id": 7, "name": "java" },
    { "id": 31, "name": "javascript" }
  ],
  "info": { "page": 1, "per_page": 20, "count": 2, "more_records": false }
}
```

**204 No Content** when no skill matches.

A skill's `id` is a plain number, not a UUID. Skills are shared reference data with nothing private in them, so there is nothing to protect by hiding the internal id.

## 9. Search candidates

`GET /recruitcrm/v1/candidates/search`

Finds candidates where the given text appears in any of the searched fields. A filter tests one named field; search looks across several at once.

| Query parameter | Type | Default | Rules |
|---|---|---|---|
| `word` | string | — (required) | The text to search for, 2–100 chars after trimming. Missing returns `MANDATORY_NOT_FOUND`; too short or too long returns `INVALID_DATA` |
| `filters` | string (JSON, URL-encoded) | — | Optional. The same [filter format](#filter-format) as the list API; a candidate must match both the search and the filter |
| `page` | integer | 1 | ≥ 1 |
| `per_page` | integer | 20 | 1–50 |

**Searched fields:** `first_name`, `last_name`, `email`, `mobile_no`, `current_title`, `current_company`, `summary`, and skill names.

**Matching rules**
- The text may appear anywhere in a field, including inside a word: `ram` finds "Raman" and "Sriram".
- Matching is case-insensitive.
- `word` is split on spaces into terms. Every term must be found, but each can be in a different field: `priya java` finds a candidate named Priya who has the Java skill.
- Skill names are matched against the system skill list, so `java` also finds candidates with the `javascript` skill.
- Characters that have a special meaning in SQL patterns (`%`, `_`) are treated as plain text.

**Example:** `GET /recruitcrm/v1/candidates/search?word=priya%20java&page=1&per_page=20`

**Response: 200 OK**, in the same shape as the list API, sorted by `modified_time DESC`, then `id DESC`

```json
{
  "candidates": [
    { "id": "0193f2a4-7c1e-7b3a-9f2d-4e5a6b7c8d9e", "first_name": "Priya", "...": "same fields as Get one candidate" }
  ],
  "info": { "page": 1, "per_page": 20, "count": 1, "more_records": false }
}
```

**204 No Content** when nothing matches.

Search runs without a search index in this version, so it reads every candidate that passes the filter. See [scaling.md](../scaling.md) for the planned path.

---

## Errors

Every error uses the same shape. For record-level errors (create and update), it appears inside the `candidates` array, one entry per record. For request-level errors, it is the whole body.

```json
{
  "code": "INVALID_DATA",
  "details": {
    "api_name": "linkedin_url",
    "expected": "a URL starting with https://www.linkedin.com/"
  },
  "message": "invalid data",
  "status": "error"
}
```

| Code | HTTP | When | `details` |
|---|---|---|---|
| `INVALID_DATA` | 400 | A field or parameter fails validation (format, length, enum, date rule, `per_page` over 50) | `api_name`, `expected` |
| `INVALID_DATA` | 404 | Update or delete: no candidate with the given `id` (get by id returns 204 instead) | `api_name: "id"` |
| `MANDATORY_NOT_FOUND` | 400 | A required field is missing | `api_name` |
| `NOT_ALLOWED` | 400 | The update includes a non-editable field (email, mobile_no, read-only fields) | `api_name` |
| `DUPLICATE_DATA` | 409 | The email already belongs to another candidate | `api_name: "email"`, `id` of the existing candidate |
| `CONFLICT` | 409 | `version` doesn't match; the record was changed by someone else | `current_version` |
| `INVALID_QUERY` | 400 | Malformed filter JSON, unknown field, unsupported comparator, or a value that doesn't match the comparator or field type | See [Filter format](#filter-format): `path`, plus `supported_comparators`, `expected` or `reason` |
| `LIMIT_EXCEEDED` | 400 | More than 5 records in a create request, more than 15 skills on one candidate, more than 50 work experience or education entries for one candidate, or more than 10 filter conditions | `limit` |
| `INVALID_REQUEST` | 400 | Malformed JSON, or the `candidates` array is missing or empty | — |
| `INTERNAL_ERROR` | 500 | An unexpected server error | `request_id` (no internals exposed) |

**Example: request-level error**
```json
{
  "code": "INVALID_QUERY",
  "details": { "path": "criteria.group[1].field.api_name", "reason": "unknown field 'salary'" },
  "message": "invalid criteria",
  "status": "error"
}
```

**Example: partial failure on create (207)**
```json
{
  "candidates": [
    { "code": "SUCCESS", "details": { "id": "0193f2a4-7c1e-7b3a-9f2d-4e5a6b7c8d9e" }, "message": "candidate created", "status": "success" },
    { "code": "DUPLICATE_DATA", "details": { "api_name": "email" }, "message": "duplicate data", "status": "error" }
  ]
}
```

## Not covered yet

- Authentication, rate limits and request-size limits.
