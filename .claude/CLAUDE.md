# folding-stats

@../ai-sandbox/rules/CLAUDE.md

The Folding@Home Team Competition: members of one [Folding@Home](https://foldingathome.org/) team form subteams, which compete each month on points
that are normalised by hardware. It is a Spring Boot backend, a static frontend behind Caddy and a PostgreSQL database, each in a container.

`README.md` is the guide for admins, and `CONTRIBUTING.md` for developers.

## Status

As of January 2027. Update this section when something here changes.

- **No competition is running.** The README still calls `etf.axihub.ca` live, but it isn't. The next launch will be on the current, Caddy-based setup.
- **The points of the old competition must be kept**, but not its users: a redeployment starts with new users and passkeys. The owner has the data as
  a `backup.zip` export, which isn't in this repo: ask for it when it is needed, and never commit it, as it has users' passkeys.
- **The REST API and Java client may change incompatibly.** Only the UI and this repo's tests use them.
- The owner develops, deploys and administers it, on a server that someone else manages.
- Recently done: Caddy replaced Nginx, the shared gate and updater were adopted, and the historic stats pages were fixed.

### External services

Checked on 2027-01-01.

| Service | Used for | State |
| ------- | -------- | ----- |
| Folding@Home (`api2.foldingathome.org`) | Points (`/user/<name>/stats`) and work units (`/bonus`) | Healthy. The first answer is no longer an old one, and short parallel bursts aren't refused: see "What was measured" in `docs/spec.md` |
| LARS PPD database (`folding.lar.systems`) | Every GPU's average PPD and multiplier | **Blocked**: HTTP 403 with a Cloudflare challenge, also for the backend's own request. Only tested from the sandbox |

When LARS isn't available, an admin can import the hardware from a file on the admin page: LARS's own JSON, saved with a browser, or a list of
hardware. No documented LARS API was found, and the undocumented `api-folding.lar.systems` is blocked too. The owner's contact there has left, and
other messages got no reply. Don't build a scraper that passes the challenge by imitating a person.

## Decisions

Agreed with the owner in January 2027, but not implemented yet. A large rewrite is acceptable. `docs/spec.md` is the approved
specification, `docs/implementation-plan.md` has the steps, and `docs/implementation-commits.md` every commit, with the progress.

- **One commit at a time**: replace or remove one thing (a class, not a group of them), then stop for the owner's review **before
  committing**. After their approval, tick it in `docs/implementation-commits.md`, commit, and only then start the next one.
- **Backend**: stay on Java and Spring Boot, with less custom code around it, in one Maven module with a package for each feature.
- **Database access**: jOOQ through `spring-boot-starter-jooq`, and Flyway for migrations. Don't add Spring Data or JPA.
- **New UI**: React, TypeScript and Vite, as static files served by Caddy. Development uses a container with Vite's server and the source mounted, for
  live reload.
- **Pagination**: none by default. Only add it to an endpoint that is shown to need it.

## Goals

Modernise the project, then only maintain it. The new UI comes first. The rest is in no agreed order:

1. **New UI.** The current one is a poor implementation, to be replaced rather than extended.
2. **Security, performance and best practices.** This includes:
    - OIDC login with roles for day-to-day administration, and one local superuser for "break glass" access. Today there are two local accounts, only
      created with a new database, and the UI keeps the Basic credentials in the browser's session storage.
    - Database migrations. `docker/database/scripts/init/` only runs on an empty database, so an existing one never gets a schema change.
3. **Usable by any team.** Nothing may be specific to one team or need a code change or an image rebuild:
    - Categories and their sizes. Only the sizes are configurable, the categories are in `Category.java`.
    - The schedule, hardcoded in `TeamCompetitionScheduler.java`, `docker-compose.yml` and `timer.js`, which must agree.
    - Title, links, hostname, theme and logo, read at runtime. The first three are now built into the frontend image.
    - The first year with results, hardcoded in `results.js` (2021).
    - Features that a team can turn off, such as user change requests, LARS multipliers and monthly results.
4. **Published Docker images** on `ghcr.io`. This needs the runtime configuration of goal 3.
5. **CPU support.** CPUs can only be added by hand, and only compete as a wildcard.
6. **Finished documentation.** `CONTRIBUTING.md` has empty sections and outdated jOOQ steps, and the Swagger docs are incomplete.

## Build, test and lint

```bash
.github/scripts/lint_and_tests.sh             # The gate: every lint and test, in Docker. --list shows its steps
.github/scripts/lint_and_tests.sh java        # Only the Maven project. Starts docker-compose-dev.yml's containers, and removes them afterwards
```

Run the gate before handing work back. The integration and UI tests need the development containers, so a plain `mvn clean install -Dall` fails
without them.

Each suite can also run alone, with the development containers started first. They share a database, so never run both at the same time:

```bash
docker compose --file docker-compose-dev.yml up --build --detach --wait
mvn test --projects folding-stats-rest --also-make -Dmaven.test.skip=false -Dskip-ui-tests=false            # Only the UI tests
mvn test --projects folding-stats-rest --also-make -Dmaven.test.skip=false -Dskip-integration-tests=false   # Only the integration tests
```

## Layout

| Path | Contents |
| ---- | -------- |
| `folding-stats-api/` | The API module, which the other modules build on |
| `folding-stats-jar/` | The business logic, database access, and stats and LARS retrieval |
| `folding-stats-rest/` | The Spring Boot REST application, and the integration and UI tests, which run against the running containers |
| `folding-stats-client-library-java/` | A Java client for the REST endpoints |
| `testsuite-performance/` | Performance tests against the running containers |
| `docker/` | The images of the backend, database and frontend. The frontend's source is here too |
| `ai-sandbox/`, `code-quality-config/` | Submodules pinned to a release: never edit them here |

## How it works

- **A user is one piece of hardware.** Each has its own passkey, as that is the only way to get the points of a single GPU from Folding@Home.
- **Stats**: `(total points - initial points) * hardware multiplier + offset`, in `UserTcStatsCalculator`. Changing a user's hardware, username or
  passkey, or a hardware's multiplier, resets the initial stats and moves the points so far to the offset, so that earned points aren't
  recalculated. Changing team, or deleting a user, leaves a "retired user" with the old team until the end of the month.
- **Initial stats**: a user without any gets their current total at the next update that reaches Folding@Home. So to start counting again, delete them
  (a reset, or when Folding@Home isn't available), and never set them from old totals.
- **Schedule**, in UTC: stats are updated at xx:55 from the 3rd of the month. On the last day, at 23:57, the results are stored, the stats reset, the
  hardware updated from LARS, and the deferred user changes applied. On the 3rd, at 00:15, the stats are reset again and the initial stats retrieved.
  Jobs run on their own threads, so anything that updates, stores or resets all stats must use `StatsLock`.
- **State**: `SystemStateManager` and `ParsingStateManager` are static, and `Storage` caches the database in memory. So only one backend can run, and
  after changing the database directly, restart it: cached users and teams never expire.
- **Caches**: anything retrieved as a whole (hardware, teams, users, retired users) uses `CompleteCache`, which never evicts. Never give it a size
  limit or expiry: a partial cache silently drops users from the stats.
- **Folding@Home team**: the team number in `PointsUrlBuilder` (37726) doesn't matter and isn't a team setting. The code reads `earned`, which is the
  total for the user and passkey on every team. Only `contributed`, which isn't read, depends on the team.
- **PPD data**: every source (LARS, a file) converts its own format to `PpdData`, and `PpdHardwareUpdater` only knows that. Add a source by converting
  to it, never by changing the updater. `completeTypes` says which hardware types the source has in full: only those can be deleted from the system.
- **Time** is always UTC. Use `LocalDateTime` with the database, never `java.sql.Timestamp`, which uses the JVM's time zone. `DateTimeUtils` is the
  clock: take it as a parameter where a test needs to control the time, as `PostgresDbManager.create` does.
- **REST endpoints** declare their access with `@RolesAllowed` or `@PermitAll`, and `@ReadRequired` or `@WriteRequired` to be refused while the system
  is busy. Passkeys are secret: return users and user changes with `hidePasskey()`, unless the endpoint is for admins and needs them.
- **Test deployments** (`DEPLOYMENT_TYPE: test`) replace Folding@Home and LARS with the stubs in `folding-stats-rest/.../rest/stub/`, so passing tests
  say nothing about the real services.
- **Generated code**: `folding-stats-jar/.../db/postgres/gen/` is made by jOOQ from the schema. Never edit it by hand.

## Conventions

- Fix what a linter finds. The project's own linter settings are in `code-quality-config-overrides/`.
- Commit messages are `[Category] Short description`, on `master`.
