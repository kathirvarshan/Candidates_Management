# Testing

> **Status:** in progress. Backend development is completed; testing and code review are under way.

## Done so far

Manual testing of every endpoint against a real MySQL 5.7.30 database, checking both the responses and the stored rows:

- **Create:** a mixed request returning one result per record, with 207 for partial success; duplicate email; request limits.
- **Reads:** get by id, 204 for an unknown or malformed id, and `include_inner_details`.
- **List and filter:** the `equal`, `in`, `starts_with`, `between`, `greater_than` and `greater_equal` comparators, conditions joined in a group, skills by id and by name, time values, paging and `more_records`; filter errors, including the list of supported comparators.
- **Search:** several terms across fields and skill names, alone and combined with a filter.
- **Update:** partial update, clearing a field with `null`, skill additions and removals writing only the changed rows, version conflict, fields that cannot be changed.
- **Work experience and education:** month-and-year periods, the status rule, and the ownership check across two candidates.
- **Delete:** the candidate's skills, work experience and education are removed with it.
- **UI:** the page and every call it makes.

## In progress

- **Not yet exercised by hand:** the remaining comparators (`not_equal`, `less_than`, `less_equal`), groups nested inside groups, and the limits of 15 skills and 50 entries per candidate.
- **Unit tests:** validation rules, the filter parser, the skills change logic, period and time conversions.
- **Integration tests:** against real MySQL 5.7, covering the query builder, transactions and the skills write path.
- **API tests:** endpoint behaviour, error codes, pagination.
- **Query-count assertions:** fail the build if a request runs more SQL statements than expected (catches N+1 queries).
- **Browser tests** of the UI.
- **Code review:** manually, and by a separate AI agent.

## How to run

The automated tests are not in the repository yet. To try the application by hand, follow "How to run" in the [README](../README.md) and load sample data with `python3 scripts/seed-sample-data.py`.
