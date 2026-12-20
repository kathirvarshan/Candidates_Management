# Request Flow

> **Status:** backend development is completed. The request flows are documented in section 7 of the [implementation plan](implementation-plan.md), next to the classes that implement them.

That section covers, step by step:

- Create candidates, with one transaction and one result per record
- Get one candidate, with optional inner details
- List and filter
- Search
- Update a candidate, including the version check and the skill changes
- Work experience and education
- Skills

The layers and their responsibilities are in section 3 of the same document, validation in section 5 and error handling in section 6.
