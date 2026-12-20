#!/bin/bash
# Runs the application. The "local" profile reads config/application-local.properties,
# which holds the database password and is not committed.
cd "$(dirname "$0")/.."
exec java -cp "out/classes:lib/*" com.candidates.CandidatesApplication --spring.profiles.active=local "$@"
