# Rewrite specification

Status: **approved by the owner** (January 2027). Nothing here is implemented yet.

This describes what the rewritten system does and how it is built. Rules marked **(changed)** differ from the current code on purpose, and everything
else must behave as it does today. [Decisions](#decisions) lists what the owner has decided.

## Scope

- One competition for one Folding@Home team, whose members form subteams. One deployment serves one competition.
- Nothing in the code or the images is specific to one team.
- A single backend instance. Scaling out is not a goal.
- The REST API may change incompatibly, as only the UI and this repo's tests use it.
- The points of the old competition are kept and stay viewable. Its users and passkeys aren't.

## Technology

| Part | Choice |
| ---- | ------ |
| Backend | Java and Spring Boot, in one Maven module |
| Database | PostgreSQL, with jOOQ (`spring-boot-starter-jooq`) and Flyway. No Spring Data or JPA |
| Security | Spring Security: OIDC, and one local superuser |
| API documentation | OpenAPI, generated from the code. The RAML is deleted |
| Frontend | React, TypeScript and Vite, as static files served by Caddy |
| Frontend data | TanStack Query, with TypeScript types generated from the OpenAPI document |

## Terms

| Term | Meaning |
| ---- | ------- |
| Hardware | A GPU or CPU model, with its average PPD and multiplier |
| Team | A subteam in the competition |
| User | One piece of hardware, identified by a Folding@Home username and passkey. A person with two GPUs is two users |
| Category | A slot type in a team, such as "AMD GPU", which limits the hardware that can fill it |
| Total | What Folding@Home reports for a username and passkey, since the passkey was made |
| Stint | A period in which a user's team, hardware multiplier, username and passkey were all the same |

## Points

### Calculation

For one stint:

```text
points            = max(0, current total points - total points at the start)
multiplied points = round(points * multiplier)
units             = max(0, current total units - total units at the start)
```

A user's score for the month is the sum of their stints on their current team, plus any manual adjustments. Each stint is rounded on its own, so points
that were already earned never change afterwards.

Example: a user earns 1,000 points with a multiplier of 1.50, then moves to hardware with a multiplier of 2.00 and earns 500 more. The score is
`round(1000 * 1.5) + round(500 * 2.0) = 2500`.

### Stints

Stints replace the current initial, offset and retired stats. They give the same scores, but keep the history of how a score was reached. [How to
store a month's points](./points-storage.md) explains why, with an example.

| Event | What happens |
| ----- | ------------ |
| A user is created | A stint starts, from the current total |
| The user's hardware, or the multiplier of their hardware, changes | The stint ends and a new one starts with the new multiplier |
| The Folding@Home username or passkey changes | The stint ends. The new one starts from the total of the new username and passkey |
| The user changes team | The stint ends and stays with the old team. The new one starts at 0 points for the new team |
| The user is deleted | The stint ends and stays with the team |
| A month starts | A new stint starts for every user |
| The display name, category, links or captain change | Nothing |

Rules:

1. When a stint ends, its points are updated from Folding@Home first, if it is available. **(changed)** Today, a change of hardware or multiplier
   drops what was earned since the last hourly update.
2. If Folding@Home isn't available, the stint ends with the last stored total. The next one starts from that same total, unless the username or
   passkey changed.
3. If there is no known total to start from, the stint starts without one, and takes the total of the next update that reaches Folding@Home. It must
   never start from an older total or from 0, which would count points from before the competition.
4. Changes made outside the competition period start and end no stints, as nothing is being counted.
5. Ending one stint, starting the next and saving the user happen in one database transaction.

### Retired users

A team keeps the points of users who left it. They are shown as "retired users" until the end of the month: one for each time that a user with points
left the team. Retired users count towards the team's score, but aren't in the category leaderboards, and always rank below the active users of their
team.

### Manual adjustments

An admin can add or remove points and units for a user, for example after a passkey was used on two GPUs. An adjustment has points, multiplied points
or both, and units. If only one kind of points is given, the other is calculated with the user's current multiplier.

The UI asks for the score that the user should have, and sends the difference. Each adjustment is stored with who made it, when, and a reason.
**(changed)** Today an adjustment leaves no record.

### Ranking

- Teams, users in a team, and users in a category are ranked by multiplied points, highest first.
- Every entry has its rank, the difference to the leader, and the difference to the entry directly ahead.
- On equal points the order is by display or team name, so that it doesn't change between requests. **(changed)**

## Competition schedule

All times are UTC. These are the defaults, and each is a [setting](#settings).

| When | What |
| ---- | ---- |
| The 3rd, 00:15 | The month opens: a stint starts for every user |
| Every hour at xx:55, while open | Totals are retrieved and scores updated |
| The last day, 23:57 | The month closes |

Between closing and opening there is a break, in which nobody earns points.

Closing a month runs these steps in order:

1. End all stints and store the month's result, unless nobody has any points.
2. Update the hardware from the PPD source, if that is enabled.
3. Apply the user changes that were approved for next month.

Rules:

1. Whether the competition is open follows from the clock and the database, never from a state in memory. **(changed)** Today a restart or a new user
   during the break turns the updates back on.
2. Each step records that it finished. If the backend was down or a step failed, the remaining steps run at the next start. **(changed)** Today a month
   isn't stored if the backend is down at 23:57.
3. A month that closes late only contains what was stored before its closing time, so nothing from the break is counted.
4. If the backend was down when a month should have opened, it opens at the next start, from the totals of that moment.
5. Only one update, opening or closing runs at a time.
6. The steps of a close are independent: if the PPD source isn't available, the hardware is kept and the user changes are still applied.

## Updating the stats

For every active user:

1. Retrieve the points (`score`) and work units (`wus`) from `/user/<name>?passkey=<passkey>`, in one request. **(changed)** Today this takes two
   endpoints, and two requests to each.
2. After a `429` (too many requests) or a failed connection, wait and try again, with a configurable number of attempts and delay.
3. Store the raw total and the new score in one transaction. Every value that Folding@Home reports is kept, so that scores can be calculated again.

Up to 4 users are retrieved at the same time, which is configurable. **(changed)** After a `429`, the rest of that update continues one at a time. See
[what was measured](#what-was-measured).

Rules:

- `score` and `wus` are the totals for the username and passkey on every team. The entries in `teams` aren't used.
- An answer without a `score` means that the passkey has no points yet, and counts as 0. An unknown username gives a `404`.
- One user's failure never stops the others. Their score stays as it was, and the next update catches up, as totals are cumulative.
- No database transaction is open during a request to Folding@Home.
- The admin page shows when each user was last updated, and the last error.
- Usernames and passkeys are encoded in URLs, and passkeys never appear in logs, also not as part of a URL. **(changed)** They are logged today, in one
  case as a warning.

### What was measured

On 2027-01-01, with public usernames and without passkeys:

| Question | Result |
| -------- | ------ |
| Is the first answer an old one? | Not any more. In 36 comparisons for 12 users, the first and second answer were always the same. After pauses of 10 and 20 minutes, 22 of 24 first answers already had new points, and the other two users had none |
| Are parallel requests refused? | Not in short bursts of up to 16 requests, on three endpoints. Longer series weren't tested |
| Is there one request for many users? | No. Lists of a team's members exist, but not by passkey |
| Is there a better endpoint? | Yes: `/user/<name>` and `/uid/<id>/totals` return points and work units together. Their points were always equal to `earned` |
| How often do the points change? | Every few minutes, in batches |

The owner repeated it with a real passkey on 2027-01-02: `score` was equal to `earned`. `wus` was about 4% higher than `finished` from `/bonus`, so
the two don't count the same work units. That is fine as long as a stint's start and later totals both come from `wus`, as only the difference
counts. Never compare a `wus` total with a stored `finished` total: the switch needs a new database, or new initial stats for every user.

Still to check, in the step that replaces the HTTP client: the first answer with a real passkey after a pause of an hour, and that `wus` increases by
one for each finished work unit.

The API describes itself in `https://api2.foldingathome.org/openapi-spec`. It documents no limit on the number of requests.

## Hardware and PPD data

Hardware has a unique name (ignoring case), display name, make (AMD, Intel or NVIDIA), type (CPU or GPU), multiplier (1.00 or higher) and average PPD
(1 or higher). The multiplier is the average PPD of the best hardware of the same type, divided by that of this hardware, and rounded to two decimals.

- Hardware can't be deleted while a user has it.
- Every PPD source converts its data to one common format. That format says which hardware types the source has in full.
- An update creates new hardware and updates hardware whose multiplier or PPD changed. It only deletes hardware that is missing from the source if the
  source has that type in full, and no user has the hardware.
- Sources: LARS (when it can be reached), and a file uploaded by an admin. The file is either LARS's own JSON or a list of hardware, and never deletes
  anything.
- Invalid LARS entries are skipped. An invalid entry in a list of hardware rejects the whole file.
- No source may get past a bot challenge by imitating a person.

## Teams and users

### Validation

| Field | Rule |
| ----- | ---- |
| Team name | Required, and unique ignoring case |
| Folding@Home username | Required. Letters, digits, `.`, `_` and `-` |
| Passkey | Exactly 32 hexadecimal digits **(changed)**: today any letter and longer values are accepted, which Folding@Home refuses |
| Username and passkey | Unique together, ignoring case |
| Display name | Required |
| Links | Optional. An `http` or `https` URL |
| Category | One of the configured categories, and it allows the make and type of the hardware |

### Rules

- A team has at most the configured number of users in each category.
- A new username and passkey must have at least one completed work unit, to show that it is in use. If Folding@Home isn't available, this can't be
  checked and the request is refused.
- A team has at most one captain. Making a user the captain removes the previous one.
- A captain can't be deleted: another user has to become the captain first.
- A team can't be deleted while it has users.
- A deleted user is kept as inactive, without their passkey, so that their history and the team's stay complete. **(changed)** Today deleting a user
  deletes their history.

## User change requests

A user can ask for a change of their Folding@Home username, passkey, live stats link or hardware, without logging in. Their current passkey proves who
they are.

```text
REQUESTED_NOW or REQUESTED_NEXT_MONTH
    -> REJECTED
    -> COMPLETED             (approved now: applied immediately)
    -> APPROVED_NEXT_MONTH   (applied when the month closes) -> COMPLETED
```

- The admin decides when the change is applied, whatever was requested.
- A request is refused if it changes nothing, if the same request is already open, or if the current passkey is wrong.
- A new username or passkey needs a completed work unit, as for a new user.
- The current passkey is checked before anything else about the request, so that nobody else can find out which requests are open. **(changed)**
- Only admins can see the requests. **(changed)** The UI confirms that a request was received, and says that an admin will review it. Users can't look
  up its state, as they don't have accounts.
- Only the fields that the user asked to change are applied, as an admin may have changed others since.
- A deferred change that can no longer be applied stays open, and the admin page shows why. **(changed)**
- Passkeys are removed from a request when it is completed or rejected. **(changed)**
- Requests are rate limited by address, as anyone can send them. **(changed)**

## Roles and security

| Who | Login | Access |
| --- | ----- | ------ |
| Visitor | None | All public pages, and sending a change request |
| Admin | OIDC | Managing hardware, teams, users, requests, adjustments and settings, and running a manual update |
| Superuser | Local password | The same as an admin, plus resetting the month. Meant for when OIDC isn't available |

- Access is denied unless an endpoint says otherwise. **(changed)**
- Login gives a session in an `HttpOnly`, `Secure`, `SameSite=Lax` cookie. The browser never stores credentials. CSRF protection is on.
- CORS is off, as the UI and API share an origin.
- A configurable OIDC claim and value make someone an admin. Anyone else who logs in is a visitor.
- OIDC is optional: without it, only the superuser can log in.
- The superuser is set in the configuration, and changing the password there takes effect at the next start. Failed logins are rate limited.
- The `read-only` account is dropped, as no endpoint uses it.
- Passkeys are only returned by separate admin endpoints, when the admin asks to see one.
- Every change by an admin is stored in an audit table, with their name, the time and what changed, and is shown on the admin page.

## Configuration

There are two kinds of configuration, and neither is built into an image.

### Deployment

Environment variables or Docker secrets, which are read at every start: the database, hostname, certificates, OIDC and the superuser. They aren't shown
or changed in the UI, as a mistake could lock everyone out. The backend refuses to start if one is invalid, and says what is wrong.

### Settings

Stored in the database and changed by an admin on the settings page, without a restart:

| Setting | Default | Environment variable for the first start |
| ------- | ------- | ---------------------------------------- |
| Title | Folding@Home Team Competition | `TITLE` |
| Links, each with a name and URL | None | `FORUM_LINK` |
| Logo | The Folding@Home Team Competition logo | None |
| Theme color | The default theme | `THEME_COLOR` |
| Opening day and time | The 3rd, 00:15 | `OPENS_ON_DAY`, `OPENS_AT` |
| Closing time, on the last day | 23:57 | `CLOSES_AT` |
| Minute of the hourly update | 55 | `UPDATE_MINUTE` |
| Categories | AMD GPU, nVidia GPU and Wildcard, with one user each | `USERS_IN_AMD_GPU`, `USERS_IN_NVIDIA_GPU`, `USERS_IN_WILDCARD` |
| User change requests, monthly results, LARS updates | On | `ENABLE_USER_CHANGE_REQUESTS`, `ENABLE_MONTHLY_RESULTS`, `ENABLE_LARS_UPDATES` |

- **The environment variables only count at the first start**, when the database has no settings yet. After that the database is used, and changing the
  variable does nothing. If the two differ, the backend logs it at startup, so that this doesn't come as a surprise.
- All variables are optional. Anything more detailed, such as a new category, is done on the settings page.
- Settings are checked and saved together, or not at all. Each change is stored in the audit table with the old and new value.
- If two admins edit the settings at once, the second one is told to reload, instead of overwriting the first.
- The logo is a PNG or WebP of at most 1 MB, and is stored in the database. SVG is refused, as it can contain scripts.
- The public settings are served to the UI by the API. The UI has none of its own.

### Changing the schedule

- A new opening or closing time applies from the next month, so that the rules don't change during a competition. The page shows from when.
- The minute of the hourly update applies immediately.
- The schedule is checked against the current settings every minute, instead of being fixed when the backend starts.

### Changing the categories

A category has an ID, name, size, and the makes and types of hardware that it allows. Without makes or types, it allows all of them. This also gives CPU
categories without a code change.

- The ID is made by the system and never changes. The name can be changed at any time.
- A category can't be removed while it has active users.
- The makes and types can't be changed so that hardware of an active user is no longer allowed.
- A smaller category keeps its users, but accepts no new ones until there is room.
- Stored results contain the names that applied at the time.

## Data model

| Table | Contents |
| ----- | -------- |
| `hardware` | As today |
| `teams` | As today |
| `settings` | The [settings](#settings), as one row with a version number, and the logo |
| `categories` | ID, name, size, order, and the allowed makes and types |
| `users` | As today, with `active`. The passkey is empty for an inactive user |
| `competition_months` | Each month, with when it opened and closed, and which closing steps finished |
| `stints` | User, team, month, multiplier, totals at the start and now, points, and start and end time |
| `adjustments` | User, team, month, points, units, reason, admin and time |
| `hourly_stats` | For each user and update: the raw total points and units, the score, **the team (changed)** and the stint. Imported rows have no stint |
| `monthly_results` | The stored result of each month, as JSON |
| `audit` | Changes by admins: who, when and what, without passkeys |
| `user_changes` | The requested values, state and times. Typed columns instead of a JSON copy of the user |

- Flyway owns the schema, and the jOOQ code is generated from its migrations during the Maven build. Neither the generated code nor jOOQ's JARs are in
  the repo.
- Times are stored as UTC in `timestamp` columns and used as `LocalDateTime`. Code that depends on the time takes a clock.
- A monthly result is complete in itself, including the names of teams, users, hardware and categories, so later changes never alter it.
- There is no cache to begin with. Add one only where a measurement shows that it's needed.

## History

The hourly (one day), daily (one month) and monthly (one year) points of a user or team.

- Each row is the increase since the previous one, never below 0.
- The first hour of a day is compared with the last update before that day in the same month. The first day of a month starts at 0.
- A team's history is what its users earned while they were on that team. **(changed)** Today it is the full history of its current users, so it
  changes when someone joins or leaves.

### Points of the old competition

- A one-off import takes the monthly results and hourly stats from the owner's backup. It is documented, and can be repeated without duplicates.
- Old users are imported as inactive, and their passkeys are never imported.
- The UI gets the available years from the API. Today the first year is hardcoded.
- The old hourly stats have no team. They are linked to the last team of the user, and the UI says that older team history may be incomplete.
- The backup is never committed.

## API

Everything is under `/api`, as JSON. Lists are returned whole: there is no pagination by default.

| Method and path | Access | Purpose |
| --------------- | ------ | ------- |
| `GET /settings`, `GET /settings/logo` | Public | Title, links, theme, categories and features |
| `GET /competition` | Public | Open or break, and the times of the next update, opening and closing |
| `GET /standings` | Public | Summary, teams with active and retired users, and the category leaderboards |
| `GET /history/users/{id}`, `GET /history/teams/{id}` | Public | With `?year=`, and optionally `&month=` and `&day=` |
| `GET /results`, `GET /results/{year}/{month}` | Public | Which months have results, and one result |
| `GET /hardware`, `/teams`, `/users`, and each with `/{id}` | Public | Without passkeys |
| `POST /user-changes` | Public | Request a change |
| `GET /session`, `POST /session`, `DELETE /session` | Public | Who is logged in, superuser login, and logout |
| `POST`, `PUT` and `DELETE` on `/admin/hardware`, `/admin/teams` and `/admin/users` | Admin | Management |
| `GET /admin/users/{id}/passkey` | Admin | Show one passkey |
| `POST /admin/users/{id}/adjustments` | Admin | Adjust points |
| `GET /admin/user-changes` | Admin | Requests without passkeys |
| `POST /admin/user-changes/{id}/approve`, `/reject` | Admin | With `now` or `next-month` for an approval |
| `POST /admin/hardware/import` | Admin | Import a file |
| `POST /admin/jobs/update`, `/admin/jobs/hardware-update`, `/admin/jobs/store-result` | Admin | Run a job now |
| `GET /admin/settings`, `PUT /admin/settings`, `PUT /admin/settings/logo` | Admin | Read and change the settings |
| `GET /admin/status` | Admin | Results of the jobs, and the last update and error of each user |
| `POST /admin/jobs/reset` | Superuser | Start the month again from the current totals |

- Errors use `application/problem+json` (RFC 9457), with a list of the invalid fields.
- A job runs in the background: the request returns `202`, and the status shows the result. Starting one that is already running gives `409`.
- Reads work during an update. Today some are refused with `503` while the system is busy, which transactions make unnecessary.

## User interface

| Page | Contents |
| ---- | -------- |
| Standings | Summary, team leaderboard, category leaderboards, and each team's active and retired users. Countdown to the next update or opening |
| History | For a user or team: hourly, daily or monthly, as a chart and a table |
| Past results | The result of a chosen month |
| Teams, users and hardware | Lists that can be sorted and filtered in the browser |
| Request a change | The form, and a confirmation after sending it |
| Admin | Requests, hardware, teams, users, adjustments, settings, jobs and status |

- Every page has its own URL, including the chosen user and dates, so that it can be shared.
- It works on a phone, with a keyboard, and in a light and dark theme.
- The standings refresh by themselves after an update.
- Times are shown in the visitor's time zone, and the competition's days and months are in UTC.

## Development and deployment

### Images

- **Backend**: as today, a small image with its own Java runtime.
- **Frontend**: a Node stage runs `npm ci`, the type check and `vite build`, and the result is copied into the Caddy image. There is no Node in
  production. Vite names files by their contents, so `hash_files.sh` and the minifier stage go.
- **Database**: the official PostgreSQL image, as Flyway creates the schema.
- All are published on `ghcr.io`.

### Live reload in Docker

Development uses a separate `ui-dev` container, which runs Vite's development server with the source mounted. Saving a file on the host updates the
browser without building an image or reloading the page:

```yaml
  ui-dev:
    image: node:<version>-alpine
    working_dir: /app
    command: sh -c "npm ci && npm run dev -- --host 0.0.0.0"
    environment:
      BACKEND_URL: "http://backend-dev:8080"
    networks:
      - development
    ports:
      - "127.0.0.1:5173:5173"
    volumes:
      - ./frontend:/app
      - ui_dev_modules:/app/node_modules
```

- `node_modules` is a volume, so that packages installed in the Alpine container and on the host never mix.
- Vite forwards `/api` to `BACKEND_URL`, so the UI and API share an origin as in production.
- A new dependency needs a restart of the container. A change to the source never does.
- On Linux, file changes reach the container by themselves. Docker Desktop on Windows or macOS may need Vite's `server.watch.usePolling`.
- `frontend-dev` stays, with the production image. The UI tests run against that one, so that what is tested is what is deployed.

## Tests

- **Points**: unit tests for every row and rule in [Stints](#stints), with a controlled clock. The scenarios of the current
  `TeamCompetitionStatsTest` are ported, and must give the same scores except where this document says **(changed)**.
- **Schedule**: opening, closing, a restart in the break, and each closing step failing.
- **Settings**: the first start, later starts with other environment variables, and each rule for changing the schedule and categories.
- **Database**: against a real PostgreSQL, with the Flyway migrations.
- **API**: the current 236 integration tests are ported to the new endpoints. Each is either ported or listed with why it isn't.
- **UI**: component tests, and a few end-to-end tests of the important flows in Chrome and Firefox, with Playwright instead of Selenium.
- **Folding@Home and LARS** are replaced with stubs that run as their own test server, so that the production code has no test endpoints.
- The gate (`.github/scripts/lint_and_tests.sh`) runs all of it, including ESLint and the TypeScript check.

## Order of work

The existing code is changed step by step, and each step is reviewed before the next. See the [implementation plan](./implementation-plan.md).

## Decisions

Made by the owner in January 2027:

| Decision | Choice |
| -------- | ------ |
| [How to store a month's points](./points-storage.md) | Stints, with every raw value from Folding@Home in the hourly rows |
| Team history | What was earned while on the team |
| Points since the last update, when hardware changes | Counted with the old multiplier |
| Admin roles | One admin role, and the superuser |
| Who can see user change requests | Only admins |
| Settings | Environment variables for the first start, and then a settings page |
