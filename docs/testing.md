# Testing

> **Status:** _TBD_. This will be written alongside the implementation.

Planned approach:

- **Unit tests:** validation rules, the criteria compiler, skill deduplication and normalisation.
- **Integration tests:** against real MySQL 5.7 (Testcontainers), covering repositories, transactions and the skills write path.
- **API tests:** endpoint behaviour, error codes, pagination.
- **Query-count assertions:** fail the build if a request runs more SQL statements than expected (catches N+1 queries).
- **Performance evidence:** EXPLAIN on about 100k seeded rows for the main list and filter queries.

How to run: _TBD_.
