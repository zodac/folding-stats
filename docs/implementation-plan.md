# Implementation plan

How the system gets from the current code to the [specification](./spec.md): what is replaced, how the code is structured, and in which order.

The work is done on the existing code, **one replacement at a time**. Each step is small enough to review on its own, leaves the gate passing, and
stops for the owner's review before the next one starts.

## Hand-rolled code to replace

| Today | Replacement |
| ----- | ----------- |
| `SecurityInterceptor`, `EncodingUtils`, login classes, and `crypt()` in the database | Spring Security |
| `DbManagerConfiguration`, `PostgresDataSource`, `DatabaseType`, and Resilience4j to retry the connection | Spring Boot's own data source |
| `QueryExecutor`, the SQL logging in every query, and raw JDBC for the history | jOOQ, with Spring Boot's `DSLContext` and transactions |
| `init-db.sql`, and 66 generated files in the repo that are updated by hand | Flyway, and jOOQ's generator in the Maven build |
| `Storage`, `CompleteCache`, and filling the caches at the start | Nothing: read from the database, and measure before adding a cache |
| `SystemStateManager`, `ParsingStateManager`, `StateInterceptor`, `@ReadRequired`, `@WriteRequired` | Transactions, and the clock for whether the competition is open |
| `StatsSender`, `PointsUrlBuilder`, `UnitsUrlBuilder`, `StatsParser`, `HttpLarsRetriever` | Spring's `RestClient` with its JSON mapping, and Spring's own retry support |
| `validate()` in each request record | Jakarta Bean Validation: `@NotBlank`, `@Pattern`, `@DecimalMin` |
| `GlobalExceptionHandler` with 19 handlers, which write JSON by hand, and `ErrorResponse` | Spring's `ProblemDetail`, and one handler for the project's own exceptions |
| `DateParser`, `DateValidator`, three date records and four date exceptions | `@RequestParam` with `Year`, `Month` and `LocalDate`, and one check in the history service |
| `EnvironmentVariableUtils`, read in static fields | `@ConfigurationProperties`, which is checked at the start |
| `DateTimeUtils`, and `DateTimeConverterUtils` with `java.sql.Timestamp` | `java.time.Clock` and `LocalDateTime` |
| `INVALID` values in the enums, and a `get(String)` in each | Jackson, which refuses an unknown value |
| `RestHeader`, `ContentType`, `CacheControl` | Spring's `HttpHeaders`, `MediaType` and `CacheControl` |
| `LoggerName`, and five log files | Spring Boot's logging, to the container's log. Lines are told apart by their logger |
| The RAML, and nine `...Endpoint` interfaces that only hold Swagger annotations | OpenAPI generated from the controllers, with annotations only where they add something |
| Folding@Home and LARS stubs inside the production code | A separate test server |

Dependencies that go: Caffeine, Resilience4j, Lombok (17 classes use it, and most of those are removed or become records), and these, which no code
imports today: Jersey, the Jakarta EE web API, `jackson-dataformat-xml` and the AspectJ starter.

### Code to keep

These are rules of the competition, for which there is no library:

- the points calculation, stints and ranking
- the schedule of a month, and the lock that lets only one update run at a time
- comparing PPD data with the existing hardware, and converting it from LARS or a file
- validation that needs the database, such as the size of a category or the single captain
- throwing away the first answer of Folding@Home, as it is often an old one from its cache

## One module

`api`, `jar` and `rest` become one module. The split has no use today:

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
├── hardware        Including the PPD sources
├── team
├── user
├── userchange
├── settings        Including categories
├── foldingathome   The client for the Folding@Home API
├── security
└── common          Errors and configuration
```

A change to teams is then in one package, instead of in five across three modules.

The test suites also move into this module:

| Suite | Where it goes |
| ----- | ------------- |
| `testsuite-integration` | `src/test/java`, and still runs against the development containers |
| `testsuite-ui` | The same, until Playwright replaces it with the new UI |
| `testsuite-performance` | Removed: it is one JMeter file for the old hardware endpoints, which the gate doesn't run |

## The client library

It is removed as a module and artifact: 17 classes that only the tests use. Deleting them at once would change every integration test, and those are
the safety net of the other steps. So it goes in two parts:

1. Its classes move to the tests, without changes. From then on it isn't built, published or documented.
2. When the new API arrives, its tests use Spring's `RestTestClient`. Each old class is deleted with the endpoints that it calls.

## Fewer classes

There are 180 classes today, without generated code: 62 in `api`, 27 in `jar`, 74 in `rest` and 17 in the client. The estimate for the result is
**about 80**. Most disappear with the replacements above. The others:

| Today | Result |
| ----- | ------ |
| Interfaces with one implementation: `DbManager`, `FoldingRepository`, `LarsRetriever`, `FoldingStatsRetriever` | The class itself |
| Wrappers that only pass calls on: `FoldingStatsRetrieverImpl`, `LarsRetrieverImpl` | Removed |
| Four layers for data: `FoldingRepositoryImpl`, `StatsRepository`, `Storage`, `PostgresDbManager` | Two: a service and a repository for each feature |
| `Stats`, `UserStats`, `UserTcStats`, `OffsetTcStats`, `RetiredUserTcStats` | `Stint`, `Adjustment`, and one record for an hourly row |
| Eight types for leaderboards and summaries, which repeat the same points and units | About four, from one `GET /standings` |
| `UserStatsParser`, `UserStatsResetter`, `UserStatsStorer`, `UserTcStatsCalculator`, two schedulers | A points service, a month service and one scheduler |
| A controller with separate validator, interface and repository for each of hardware, teams and users | Controller, service and repository |
| `RequestPojo`, `ResponsePojo`, `@Cached`, `@NotCached`, which do nothing | Removed |
| `CollectionUtils`, `StringUtils`, `NumberUtils`, `RequestParameterExtractor` | The JDK or Spring. What is left moves to where it is used |
| Ten exceptions in `rest` and six in `api` | About four: not found, conflict, invalid, and Folding@Home not available |

Some are kept apart on purpose:

- **Requests and stored records**, such as `UserRequest` and `User`. A request has no ID and contains a passkey, and a response must never contain
  one. One class for both makes it easy to leak a passkey.
- **LARS's own format and the common PPD format**, so that another source can be added without changing the updater.

The number of classes isn't a goal in itself: two small records are better than one with fields that are sometimes empty.

## Steps

### Part 1: replace hand-rolled code

The system keeps doing what it does today, with the same REST API and the current UI. So the existing integration tests check each step, and a change
to one of them has to be explained in that step.

| # | Step | What to review | What changes for users |
| - | ---- | -------------- | ---------------------- |
| 1 | One module, and the client library into the tests | Only moved files, `pom.xml`, Dockerfile and gate | Nothing |
| 2 | Configuration properties and `Clock`, and removal of the unused dependencies | How settings and time are read | An invalid setting stops the start |
| 3 | Spring Boot's data source and jOOQ | Every query, in one repository for each feature | Nothing |
| 4 | Flyway, and generated jOOQ code in the build | The schema, and how it is changed from now on | Nothing |
| 5 | Transactions, and removal of the caches and states | Which changes belong together | Requests are no longer refused during an update |
| 6 | HTTP clients for Folding@Home and LARS, and the test server | Requests, retries and errors | Passkeys are no longer logged |
| 7 | Bean Validation | The rule of each field | Passkeys over 32 characters are refused |
| 8 | Errors as `ProblemDetail` | Which error gives which status | The format of errors |
| 9 | Spring Security, still with the two accounts and Basic authentication | Who can access each endpoint | Access is denied by default |
| 10 | OpenAPI from the code, and removal of the RAML | The API documentation | One API page instead of two |
| 11 | Spring Boot's logging | What is logged, and where | `docker logs` instead of log files |

### Part 2: new behaviour

| # | Step | What to review |
| - | ---- | -------------- |
| 12 | Stints and adjustments | The points calculation, and every rule for starting and ending a stint |
| 13 | Opening and closing a month | The schedule, and recovery after a restart or failure |
| 14 | Settings and categories in the database | Rules for changing them, and the first start |
| 15 | The new API, next to the old one, with OIDC, the superuser and sessions | Endpoints, roles and login |
| 16 | The new UI: setup with live reload, and the public pages | The pages, one at a time |
| 17 | The new UI: change requests and admin pages. Then the old UI, API and its tests go | The pages, one at a time |
| 18 | The import of the old points | The result, with the owner's backup |
| 19 | Published images, and the documentation | `README.md` and `CONTRIBUTING.md` |

A step that turns out too large to review is split, for example step 3 by feature. Each step is one or more commits on `master`, and is never mixed
with another. Moving files and changing them are separate commits.
