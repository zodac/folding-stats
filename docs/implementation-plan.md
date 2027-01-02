# Implementation plan

How the system gets from the current code to the [specification](./spec.md): what is replaced, how the code is structured, and in which order.

The work is done on the existing code, **one replacement at a time**. A step is a list of small commits, each of which replaces one thing, leaves the
gate passing, and stops for the owner's review before the next one starts. [Commits of the rewrite](./implementation-commits.md) has all of them.

## Hand-rolled code to replace

| Today                                                                                                    | Replacement                                                                                |
|----------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------|
| `SecurityInterceptor`, `EncodingUtils`, login classes, and `crypt()` in the database                     | Spring Security                                                                            |
| `DbManagerConfiguration`, `PostgresDataSource`, `DatabaseType`, and Resilience4j to retry the connection | Spring Boot's own data source                                                              |
| `QueryExecutor`, the SQL logging in every query, and raw JDBC for the history                            | jOOQ, with Spring Boot's `DSLContext` and transactions                                     |
| `init-db.sql`, and 66 generated files in the repo that are updated by hand                               | Flyway, and jOOQ's generator in the Maven build                                            |
| `Storage`, `CompleteCache`, and filling the caches at the start                                          | Nothing: read from the database, and measure before adding a cache                         |
| `SystemStateManager`, `ParsingStateManager`, `StateInterceptor`, `@ReadRequired`, `@WriteRequired`       | Transactions, and the clock for whether the competition is open                            |
| `StatsSender`, `PointsUrlBuilder`, `UnitsUrlBuilder`, `StatsParser`, `HttpLarsRetriever`                 | Spring's `RestClient` with its JSON mapping, and Spring's own retry support                |
| `validate()` in each request record                                                                      | Jakarta Bean Validation: `@NotBlank`, `@Pattern`, `@DecimalMin`                            |
| `GlobalExceptionHandler` with 19 handlers, which write JSON by hand, and `ErrorResponse`                 | Spring's `ProblemDetail`, and one handler for the project's own exceptions                 |
| `DateParser`, `DateValidator`, three date records and four date exceptions                               | `@RequestParam` with `Year`, `Month` and `LocalDate`, and one check in the history service |
| `EnvironmentVariableUtils`, read in static fields                                                        | `@ConfigurationProperties`, which is checked at the start                                  |
| `DateTimeUtils`, and `DateTimeConverterUtils` with `java.sql.Timestamp`                                  | `java.time.Clock` and `LocalDateTime`                                                      |
| `INVALID` values in the enums, and a `get(String)` in each                                               | Jackson, which refuses an unknown value                                                    |
| `RestHeader`, `ContentType`, `CacheControl`                                                              | Spring's `HttpHeaders`, `MediaType` and `CacheControl`                                     |
| `LoggerName`, and six log files                                                                          | Spring Boot's logging. See [Logging](#logging)                                             |
| The RAML, and nine `...Endpoint` interfaces that only hold Swagger annotations                           | OpenAPI generated from the controllers, with annotations only where they add something     |
| Folding@Home and LARS stubs inside the production code                                                   | A separate test server                                                                     |

Dependencies that go: Caffeine, Resilience4j, Lombok (17 classes use it, and most of those are removed or become records), and these, which no code
imports today: Jersey, the Jakarta EE web API, `jackson-dataformat-xml` and the AspectJ starter.

### Code to keep

These are rules of the competition, for which there is no library:

- the points calculation, stints and ranking
- the schedule of a month, and the lock that lets only one update run at a time
- comparing PPD data with the existing hardware, and converting it from LARS or a file
- validation that needs the database, such as the size of a category or the single captain

## One module

`api`, `jar` and `rest` become one module, `backend`, next to the new UI's own folder. The split has no use today:

- `api` was meant to be shared, but only this repo uses it.
- `jar` was meant to be independent of the framework. But the business logic is mostly in `rest`, and `jar` holds the database access and HTTP
  clients, which are the parts that Spring replaces.
- Every build, the Dockerfile and each `pom.xml` repeat the same steps three times.

What is lost is the compiler's check that, for example, the calculation doesn't use the REST classes. Packages by feature replace it, where only what
other features need is `public`:

```text
net.zodac.folding
├── competition     Stints, points, adjustments, months and schedule
├── standings       Leaderboards
├── history
├── results
├── hardware
│   └── ppd         The sources of PPD data, and the update from them
├── team
├── user
│   └── change      Requests to change a user
├── settings        Including categories
├── foldingathome   The client for the Folding@Home API
├── security
└── common
    ├── configuration
    ├── exception   Errors, and their conversion to responses
    ├── rest        What the endpoints share
    ├── state       Whether the system is busy
    └── util
```

A change to teams is then in one package, instead of in five across three modules.

The test suites also move into this module:

| Suite                   | Where it goes                                                      |
|-------------------------|--------------------------------------------------------------------|
| `testsuite-integration` | `src/test/java`, and still runs against the development containers |
| `testsuite-ui`          | The same, for the tests that are kept. See [UI tests](#ui-tests)   |
| `testsuite-performance` | `src/test/jmeter`. See [Performance tests](#performance-tests)     |

## The client library

It is removed as a module and artifact: 17 classes that only the tests use. Deleting them at once would change every integration test, and those are
the safety net of the other steps. So it goes in two parts:

1. Its classes move to the tests, without changes. From then on it isn't built, published or documented.
2. When the new API arrives, its tests use Spring's `RestTestClient`. Each old class is deleted with the endpoints that it calls.

## Fewer classes

There are 180 classes today, without generated code: 62 in `api`, 27 in `jar`, 74 in `rest` and 17 in the client. The estimate for the result is
**about 80**. Most disappear with the replacements above. The others:

| Today                                                                                                          | Result                                                                   |
|----------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------|
| Interfaces with one implementation: `DbManager`, `FoldingRepository`, `LarsRetriever`, `FoldingStatsRetriever` | The class itself                                                         |
| Wrappers that only pass calls on: `FoldingStatsRetrieverImpl`, `LarsRetrieverImpl`                             | Removed                                                                  |
| Four layers for data: `FoldingRepositoryImpl`, `StatsRepository`, `Storage`, `PostgresDbManager`               | Two: a service and a repository for each feature                         |
| `Stats`, `UserStats`, `UserTcStats`, `OffsetTcStats`, `RetiredUserTcStats`                                     | `Stint`, `Adjustment`, and one record for an hourly row                  |
| Eight types for leaderboards and summaries, which repeat the same points and units                             | About four, from one `GET /standings`                                    |
| `UserStatsParser`, `UserStatsResetter`, `UserStatsStorer`, `UserTcStatsCalculator`, two schedulers             | A points service, a month service and one scheduler                      |
| A controller with separate validator, interface and repository for each of hardware, teams and users           | Controller, service and repository                                       |
| `RequestPojo`, `ResponsePojo`, `@Cached`, `@NotCached`, which do nothing                                       | Removed                                                                  |
| `CollectionUtils`, `StringUtils`, `NumberUtils`, `RequestParameterExtractor`                                   | The JDK or Spring. What is left moves to where it is used                |
| Ten exceptions in `rest` and six in `api`                                                                      | About four: not found, conflict, invalid, and Folding@Home not available |

Some are kept apart on purpose:

- **Requests and stored records**, such as `UserRequest` and `User`. A request has no ID and contains a passkey, and a response must never contain
  one. One class for both makes it easy to leak a passkey.
- **LARS's own format and the common PPD format**, so that another source can be added without changing the updater.

The number of classes isn't a goal in itself: two small records are better than one with fields that are sometimes empty.

## UI tests

The suite has 24 tests, which run in two browsers. Only four of them check what a visitor or admin would notice:

| Tests                                                          | What they check                                              | Decision                                      |
|----------------------------------------------------------------|--------------------------------------------------------------|-----------------------------------------------|
| `HistoricPagesTest` (1)                                        | The points shown on the six history pages, and their sorting | Keep until those pages are replaced           |
| `UserChangesTest` (2)                                          | An open request is shown to visitors and admins              | Keep until those pages are replaced           |
| `HardwareImportTest` (1)                                       | Importing a valid and an invalid file                        | Keep until that page is replaced              |
| `PageLoadTest` (1)                                             | Title, navigation bar and footer of every page               | Keep, as the only check that every page loads |
| `IndexTest` (6)                                                | Buttons, and CSS classes of empty tables                     | Remove                                        |
| Nine classes with one identical test each, such as `AdminTest` | Which link in the navigation bar is highlighted              | Remove                                        |
| `SwaggerUiTest` (3)                                            | The title of the API pages                                   | Remove: replaced by the OpenAPI step          |
| `NewUiTest` (1)                                                | Disabled                                                     | Remove                                        |

Nothing checks that the standings show the right points, or that an admin can log in with a wrong password, create a team or user, adjust points, or
approve a request. There is no reason to add these for the current UI, as it will be removed.

The new UI gets a new suite, written in TypeScript with Playwright next to the UI's code. Each page comes with its tests:

| Flow                | What is checked                                                                       |
|---------------------|---------------------------------------------------------------------------------------|
| Standings           | Points, order, differences and retired users, with known data                         |
| During the break    | The countdown, and no standings that look like an error                               |
| History and results | The chosen user, period and values, and that a shared link opens the same view        |
| Requesting a change | A valid request, a wrong passkey, and invalid fields                                  |
| Logging in          | As an admin and superuser, a wrong password, and an expired session                   |
| Managing            | Creating, changing and deleting hardware, a team and a user, and what is refused      |
| Approving a request | Now and for next month, and rejecting one                                             |
| Adjusting points    | The new score, and the reason in the list                                             |
| Settings            | A change is visible to visitors, and a refused one explains why                       |
| Errors              | The backend isn't available, or answers with an error                                 |
| Accessibility       | An automatic check of each page with axe, in the light and dark theme, and on a phone |

Tests find elements by their role and label, as a user does, and not by ID or CSS class. They run in Chromium and Firefox, and against the production
image.

## Performance tests

The gate already runs JMeter, but only one request for an almost empty list of hardware, which must take less than 200 ms. The test for creating
hardware is disabled. So it can't find a slow query.

The suite is expanded, and becomes a step of its own in the gate (`performance`), so that it can also be run alone:

- **Data**: its own database with a realistic competition: 50 teams, 150 users, 400 pieces of hardware, and a year of hourly stats (about 1.2 million
  rows). It is generated in SQL, and is the same each time.
- **Visitors**: 50 at the same time, who open the standings, history, past results and lists, with pauses in between.
- **Admin**: one, who creates and changes hardware, teams and users.
- **During an update**: the same visitors while the stats of all users are updated, as that is when reads were refused until now.
- **Limits**: no failed requests, and a maximum for the 95th percentile of each request. One slow answer doesn't fail the gate, as CI machines vary.
  The limits are set from the first measurements, with room to spare.

It comes early in the plan: its first results are the baseline for removing the caches, which must not make the pages noticeably slower. The paths are
variables, so that the new API only needs new values.

## Logging

What is wrong today:

- **Passkeys are logged.** Every request to create or change a user, or to change their data, is written to `audit.log` in full. They are also in some
  warnings and debug lines.
- `sql.log` never contains the queries, as they are logged as debug and the logger only accepts info.
- Ordinary mistakes of a visitor, such as an ID that doesn't exist, are logged as errors. So real errors don't stand out.
- Six files have to be searched to find out what happened at one moment, and lines of the same request can't be connected.
- A line has the name of a file instead of the class that wrote it.
- Crashes of the container need a workaround in the README to copy the files out of a volume.

The result:

| Part     | How                                                                                                                                          |
|----------|----------------------------------------------------------------------------------------------------------------------------------------------|
| Where    | Only the container's log, with rotation set in `docker-compose.yml`. One place, and it survives a crash                                      |
| Format   | Readable text by default, or JSON with a setting, for tools that collect logs. Spring Boot supports both                                     |
| Requests | Every line of a request has the same ID, which is also in the error that the user sees                                                       |
| Updates  | Every line of a stats update, or of opening or closing a month, has the ID of that run and, where it applies, of the user                    |
| Secrets  | Passkeys and passwords have their own type, which prints as `***`. A test creates and changes a user, and checks that the log has no passkey |
| Audit    | Changes by an admin go to a table, with who, when and what. They are shown on the admin page, and aren't lost with the container             |
| SQL      | jOOQ's own logging, off by default and switched on while the system runs                                                                     |

| Level   | Used for                                                                                                 |
|---------|----------------------------------------------------------------------------------------------------------|
| Error   | Something is broken and an admin has to act                                                              |
| Warning | Something failed, but the system recovers, such as Folding@Home not being available                      |
| Info    | What happened: a start, a summary of each update, a month that opened or closed, and changes by an admin |
| Debug   | Details for finding a problem, such as the calculation for one user                                      |

An hourly update is one info line with the number of users, failures and the duration, and one warning for each user that failed.

## Steps

### Part 1: replace hand-rolled code

The system keeps doing what it does today, with the same REST API and the current UI. So the existing integration tests check each step, and a change
to one of them has to be explained in that step.

| #  | Step                                                                         | What to review                                                                     | What changes for users                          |
|----|------------------------------------------------------------------------------|------------------------------------------------------------------------------------|-------------------------------------------------|
| 1  | Remove the UI tests that check nothing useful                                | Only deleted tests                                                                 | Nothing                                         |
| 2  | One module, and the client library into the tests                            | Only moved files, `pom.xml`, Dockerfile and gate                                   | Nothing                                         |
| 3  | Performance tests, as a step of the gate                                     | The data, scenarios and limits                                                     | Nothing                                         |
| 4  | Configuration properties and `Clock`, and removal of the unused dependencies | How settings and time are read                                                     | An invalid setting stops the start              |
| 5  | Logging                                                                      | What is logged, at which level, and that secrets aren't                            | `docker logs` instead of log files              |
| 6  | Spring Boot's data source and jOOQ                                           | Every query, in one repository for each feature                                    | Nothing                                         |
| 7  | Flyway, and generated jOOQ code in the build                                 | The schema, and how it is changed from now on                                      | Nothing                                         |
| 8  | Transactions, and removal of the caches and states                           | Which changes belong together, and the performance before and after                | Requests are no longer refused during an update |
| 9  | HTTP clients for Folding@Home and LARS, and the test server                  | One request for each user instead of four, in parallel, and what happens on errors | Updates are faster                              |
| 10 | Bean Validation                                                              | The rule of each field                                                             | Invalid passkeys are refused                    |
| 11 | Errors as `ProblemDetail`                                                    | Which error gives which status                                                     | The format of errors                            |
| 12 | Spring Security, still with the two accounts and Basic authentication        | Who can access each endpoint                                                       | Access is denied by default                     |
| 13 | OpenAPI from the code, and removal of the RAML                               | The API documentation                                                              | One API page instead of two                     |

Logging comes early, as passkeys are written to the log today, and the later steps then use the new way from the start. The audit table has to wait for
Flyway, so until step 7 an admin's changes are info lines.

### Part 2: new behaviour

| #  | Step                                                                                                  | What to review                                                         |
|----|-------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------|
| 14 | Stints and adjustments                                                                                | The points calculation, and every rule for starting and ending a stint |
| 15 | Opening and closing a month                                                                           | The schedule, and recovery after a restart or failure                  |
| 16 | Settings and categories in the database                                                               | Rules for changing them, and the first start                           |
| 17 | The new API, next to the old one, with OIDC, the superuser and sessions                               | Endpoints, roles and login                                             |
| 18 | The new UI: setup with live reload, and the public pages with their tests                             | The pages, one at a time                                               |
| 19 | The new UI: change requests and admin pages with their tests. Then the old UI, API and their tests go | The pages, one at a time                                               |
| 20 | The import of the old points                                                                          | The result, with the owner's backup                                    |
| 21 | Published images, and the documentation                                                               | `README.md` and `CONTRIBUTING.md`                                      |

The commits of each step, and the rules for them, are in [Commits of the rewrite](./implementation-commits.md).
