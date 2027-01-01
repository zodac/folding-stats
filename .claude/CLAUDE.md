# folding-stats

@../ai-sandbox/rules/CLAUDE.md

The Folding@Home Team Competition: a Spring Boot backend, a static frontend behind Caddy and a PostgreSQL database, each in a container.

## Build, test and lint

```bash
.github/scripts/lint_and_tests.sh             # The gate: every lint and test, in Docker. --list shows its steps
.github/scripts/lint_and_tests.sh java        # Only the Maven project. Starts docker-compose-dev.yml's containers, and removes them afterwards
```

Run the gate before handing work back. The integration and UI tests need the development containers, so a plain `mvn clean install -Dall` fails
without them.

## Layout

| Path | Contents |
| ---- | -------- |
| `folding-stats-api/` | The API module, which the other modules build on |
| `folding-stats-jar/` | The business logic, database access, and stats and LARS retrieval |
| `folding-stats-rest/` | The Spring Boot REST application |
| `folding-stats-client-library-java/` | A Java client for the REST endpoints |
| `testsuite-integration/`, `testsuite-performance/`, `testsuite-ui/` | Tests against the running containers |
| `docker/` | The images of the backend, database and frontend. The frontend's source is here too |
| `ai-sandbox/`, `code-quality-config/` | Submodules pinned to a release: never edit them here |

## Conventions

- Fix what a linter finds. The project's own linter settings are in `code-quality-config-overrides/`.
- Commit messages are `[Category] Short description`, on `master`.
