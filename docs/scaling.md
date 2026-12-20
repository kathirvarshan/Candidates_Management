# Scaling

This document describes how the design evolves as users and records grow significantly. The workload is assumed to be **read-heavy**: recruiters search and view candidates far more often than profiles change. That assumption should be confirmed with production metrics.

## Skills: a staged path

| Stage | Design | Move on when |
|---|---|---|
| 1 (now) | Normalised `candidate_skills`, plus a skill-id copy on candidates for reads | — |
| 2 | Further denormalisation of read paths (e.g. `modified_time` copied into the mapping index so a single-skill filter can read rows in order and stop at the page size) | p95 latency of list or filter queries rises; EXPLAIN shows large sorts |
| 3 | A dedicated search engine (OpenSearch / Elasticsearch) fed by change data capture or an outbox table. MySQL stays the source of truth; search and list reads move to the index | Filters scan too many rows, or ranked, typo-tolerant text search is needed |

Stage 3 is eventually consistent: a new candidate may take about a second to appear in search results. Reading a single candidate by id still goes to the DB.

## Search

Search runs today as `LIKE '%term%'` on each searched column, with no index, so it reads every candidate that passes the filter.

| Step | Design | What it gives | Limits |
|---|---|---|---|
| 1 (now) | `LIKE` on each column | Matches text anywhere in a field; nothing to maintain | Full scan; no ranking |
| 2 | An InnoDB `FULLTEXT` index on the searched text columns, queried with `MATCH … AGAINST` | Indexed word and prefix search inside MySQL, with relevance ranking; no new system to run | No matching inside a word; words under 3 characters and symbols (`C++`, `C#`) are not indexed by default; extra write cost |
| 3 | A search-optimised engine such as Elasticsearch or OpenSearch (both built on Lucene) | An inverted index over every field, relevance ranking, typo tolerance, synonyms; filters and search combine freely | A second system to run; results are eventually consistent |

In step 3, MySQL stays the source of truth. Changes reach the search engine through change data capture or an outbox table, and search and list reads move to it. This is the same engine as stage 3 of the skills path above.

## Filtering and listing

- **Indexes follow measured query patterns, not individual fields.** A few composite indexes with shared prefixes are chosen from the slow query log and EXPLAIN; any other filters are checked on the rows the index returns.
- **No `COUNT(*)` on every page.** Fetch limit + 1 rows and return a `more_records` flag instead.
- **`INDEX (modified_time, id)` plus keyset (page-token) pagination** replace the current unindexed sort and offset pagination. The list is then read from the index in order and stops at the page size, instead of sorting every matching row. Keyset pagination also removes random access to deep pages: the client moves from one page to the next with a token, so no request makes the server read and discard thousands of rows.
- **Guardrails:** a `MAX_EXECUTION_TIME` hint, a cap on the number and nesting depth of criteria, and an allow-list of filterable fields.
- **Read replicas** serve GET traffic.

## Schema evolution

- Online schema-change tools (gh-ost, pt-online-schema-change) for large-table migrations.
- Upgrading to MySQL 8 brings instant `ADD COLUMN`, multi-valued JSON indexes, enforced CHECK constraints and functional indexes.

## Data growth

- Batch bulk imports (multi-row inserts, chunked commits) so write bursts do not block reads.
- Archive inactive candidates.
- **Range partitioning by `id`** (the reason the primary key is a BIGINT): partitions follow insertion order, so old candidates can be archived or moved a partition at a time. MySQL's native partitioning has two rules that conflict with today's schema:
  - Every unique key must include the partition column. `UNIQUE(email)` and `UNIQUE(uuid)` would become `UNIQUE(email, id)` / `UNIQUE(uuid, id)`, which no longer enforce uniqueness across the table, so the application (or a separate lookup table) has to guarantee it.
  - Partitioned InnoDB tables can't have foreign keys, so `candidate_skills` would lose its FK and deletes would be done explicitly by the service.
- Shard by tenant (agency) if the platform becomes multi-tenant at scale. A sharded setup also needs a global id generator, because per-shard auto-increment values collide.

## Open

- Multi-tenancy (a `tenant_id` column).
- A generic delete layer that removes a record's children bottom-up before the parent, replacing `ON DELETE CASCADE`, so deletes work without foreign keys (partitioning) and are visible to change data capture.
