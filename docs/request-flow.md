# Request Flow

> **Status:** _TBD_. This will be written once the API and stack are decided.

Topics to cover:

- Layers: controller → service → repository, and the responsibilities of each
- Request lifecycle for create, update, delete, get and list
- Validation: field rules, cross-field rules (dates, status), URL validation
- Criteria compiler: criteria → bound-parameter SQL, field allow-list
- Transactions (the skills write path) and optimistic locking
- Error handling: exception → error code → HTTP status
- Logging: request id, structured logs, masking personal data
- Skills cache (read-through)
