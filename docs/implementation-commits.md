# Commits of the rewrite

Every commit of the [implementation plan](./implementation-plan.md), in order. Each one replaces or removes **one** thing. Tick it when the owner has
approved it.

## How each commit is done

1. Work on one commit only, with the tests that belong to it. Show what was replaced, by what, and what behaves differently.
2. Run the gate and **stop**, with the change uncommitted. Commit it only after the owner's approval, and only then start the next one.
3. If a commit needs a second replacement to work, split it or change the order here first. Never include the second one silently.
4. Moving a file and changing it are always separate commits.
5. Unused code goes in the commit that makes it unused, unless it has its own line here.
6. Anything found on the way becomes a new line here, and not an extra in the current commit.

The lists of part 1 come from the current code. Those of part 2 are checked again before each step starts, as they depend on what part 1 leaves.

## Part 1: replace hand-rolled code

### 1. Useless UI tests

- [x] 1.1 Remove the nine navigation bar tests, which are the same test nine times
- [x] 1.2 Remove `IndexTest`
- [x] 1.3 Remove `SwaggerUiTest` and `SwaggerLink`
- [x] 1.4 Remove `NewUiTest`, and its mention in `.claude/CLAUDE.md`

### 2. One module

Only moves, with the changes to `pom.xml`, the Dockerfile and the gate that each needs. The tests go first, as they depend on the other modules.

- [x] 2.1 Move `testsuite-integration` into the tests of `folding-stats-rest`
- [x] 2.2 Move `testsuite-ui` into them
- [x] 2.3 Move `testsuite-performance` into them
- [x] 2.4 Move `folding-stats-client-library-java` into them, so that it is no longer an artifact
- [x] 2.5 Move `folding-stats-jar` into `folding-stats-rest`
- [x] 2.6 Move `folding-stats-api` into `folding-stats-rest`
- [x] 2.7 Rename the one module that is left to `backend`, as it has more than the REST endpoints. The new UI goes next to it

Then the packages by feature, one at a time:

- [x] 2.8 `hardware`
- [x] 2.9 `team`
- [x] 2.10 `user`
- [x] 2.11 `user.change`
- [x] 2.12 `history`
- [x] 2.13 `results`
- [x] 2.14 `standings`
- [x] 2.15 Split `TeamCompetitionStatsController`: the admin endpoints that change points go to `competition`
- [x] 2.16 `competition`
- [x] 2.17 `foldingathome`
- [x] 2.18 `security`
- [x] 2.19 `common`, with a package each for errors, utilities, configuration, state and REST
- [x] 2.20 `db`, for the database code and the caches, until steps 6 and 8 replace them

### 3. Performance tests

- [ ] 3.1 Make the existing JMeter test a step of its own in the gate, `performance`
- [ ] 3.2 Generate the year of data in SQL
- [ ] 3.3 Scenario: 50 visitors
- [ ] 3.4 Scenario: one admin, including the disabled test that creates hardware
- [ ] 3.5 Scenario: visitors during a stats update
- [ ] 3.6 Set the limits from the first measurements, and record these as the baseline

### 4. Configuration, clock and small helpers

Dependencies that no code imports:

- [ ] 4.1 Remove Jersey
- [ ] 4.2 Remove the Jakarta EE web API
- [ ] 4.3 Remove `jackson-dataformat-xml`
- [ ] 4.4 Remove the AspectJ starter

`EnvironmentVariableUtils` becomes `@ConfigurationProperties`, for one class at a time:

- [ ] 4.5 `TeamCompetitionScheduler`: what happens at the end of a month
- [ ] 4.6 `LarsHardwareUpdater`: the URL of LARS
- [ ] 4.7 `InvalidUrlHandler`: the redirect
- [ ] 4.8 `SwaggerConfiguration`: the contact and links
- [ ] 4.9 `Category`: the size of each category

`LoggerName` follows in step 5. The Folding@Home classes follow in step 9, where `EnvironmentVariableUtils` itself goes.

`DateTimeUtils` becomes `java.time.Clock`, for one use at a time:

- [ ] 4.10 `TeamCompetitionScheduler`
- [ ] 4.11 `UserStatsStorer`, `UserStats` and `UserTcStats`
- [ ] 4.12 `MonthlyResult`
- [ ] 4.13 `UserChange`
- [ ] 4.14 `PostgresDbManager` and its query classes
- [ ] 4.15 `Responses` and the test code, and remove `DateTimeUtils`

Helpers that the JDK or Spring already has:

- [ ] 4.16 `RestHeader` becomes `HttpHeaders`
- [ ] 4.17 `ContentType` becomes `MediaType`
- [ ] 4.18 The project's `CacheControl` becomes Spring's
- [ ] 4.19 Remove `CollectionUtils`
- [ ] 4.20 Remove `StringUtils`
- [ ] 4.21 Remove `NumberUtils`
- [ ] 4.22 Remove `RequestParameterExtractor`
- [ ] 4.23 `RestUtilConstants`: inject Spring's JSON mapper instead

Code that does nothing:

- [ ] 4.24 Remove `RequestPojo`
- [ ] 4.25 Remove `ResponsePojo`

### 5. Logging

Passkeys first, as they are the real problem:

- [ ] 5.1 A type for passkeys that prints as `***`, with a test that no passkey is logged
- [ ] 5.2 The same for passwords

`LoggerName` and its files, one at a time:

- [ ] 5.3 `sql.log`
- [ ] 5.4 `lars.log`
- [ ] 5.5 `stats.log`
- [ ] 5.6 `security.log`
- [ ] 5.7 `audit.log`, as info lines until the `audit` table in step 7
- [ ] 5.8 The last file, the volume and the workaround in the README, and remove `LoggerName`

Then what is logged:

- [ ] 5.9 Log4j2 and `log4j2.xml` become Spring Boot's default logging
- [ ] 5.10 The name of the class in each line, instead of its file
- [ ] 5.11 JSON as an optional format
- [ ] 5.12 An ID for each request
- [ ] 5.13 An ID for each stats update, and for each run at the end or start of a month
- [ ] 5.14 The right level for a visitor's mistakes, which are errors today
- [ ] 5.15 One summary line for each stats update

### 6. Data source and jOOQ

The connection:

- [ ] 6.1 Remove `DatabaseType`, as there is only PostgreSQL
- [ ] 6.2 Remove Resilience4j, which retries the connection at the start
- [ ] 6.3 `PostgresDataSource` becomes Spring Boot's data source
- [ ] 6.4 `DbManagerConfiguration` becomes `spring-boot-starter-jooq`

The queries. Each commit moves those of one feature from `PostgresDbManager` to a repository of its own, with Spring Boot's `DSLContext`:

- [ ] 6.5 The SQL logging in every query becomes jOOQ's own
- [ ] 6.6 Hardware
- [ ] 6.7 Teams
- [ ] 6.8 Users
- [ ] 6.9 User changes
- [ ] 6.10 Initial stats
- [ ] 6.11 Total stats
- [ ] 6.12 Offset stats
- [ ] 6.13 Hourly stats
- [ ] 6.14 Retired users
- [ ] 6.15 Monthly results
- [ ] 6.16 System users
- [ ] 6.17 Hourly history, from raw JDBC
- [ ] 6.18 Daily history, from raw JDBC
- [ ] 6.19 Monthly history, from raw JDBC

What is left:

- [ ] 6.20 Remove `DateTimeConverterUtils` and `java.sql.Timestamp`
- [ ] 6.21 Remove `QueryExecutor`
- [ ] 6.22 Remove `RecordConverter`
- [ ] 6.23 Remove `DbManager`, `PostgresDbManager` and `InMemoryDbManager`

### 7. Flyway and generated code

- [ ] 7.1 `init-db.sql` becomes the first Flyway migration
- [ ] 7.2 The database tests use the migrations, instead of their own copy of the schema
- [ ] 7.3 Generate the jOOQ code in the Maven build
- [ ] 7.4 Remove the 66 generated files from the repo, and the manual steps from `CONTRIBUTING.md`
- [ ] 7.5 The `audit` table, and writing an admin's changes to it

`system-users.sql` stays until commit 19.12, when the superuser has replaced its accounts.

### 8. Transactions, caches and states

Transactions, for one operation at a time:

- [ ] 8.1 Deleting a user, which now deletes before the retired stats are saved
- [ ] 8.2 Changing a user
- [ ] 8.3 Changing the multiplier of hardware
- [ ] 8.4 Approving a user change
- [ ] 8.5 Saving one user's stats in an update
- [ ] 8.6 Storing the results of a month
- [ ] 8.7 Resetting the stats
- [ ] 8.8 Updating the hardware from PPD data

The caches in `Storage`. Each commit measures before and after:

- [ ] 8.9 Hardware
- [ ] 8.10 Teams
- [ ] 8.11 Users
- [ ] 8.12 Retired users
- [ ] 8.13 Initial stats
- [ ] 8.14 Offset stats
- [ ] 8.15 Hourly stats
- [ ] 8.16 Total stats
- [ ] 8.17 The summary of all teams, which also uses the `WRITE_EXECUTED` state
- [ ] 8.18 Remove `InitialisationConfiguration`, which fills the caches at the start
- [ ] 8.19 Remove the debug endpoint that prints the caches
- [ ] 8.20 Remove `CompleteCache`
- [ ] 8.21 Remove `@Cached`
- [ ] 8.22 Remove `@NotCached`
- [ ] 8.23 Remove `Storage`
- [ ] 8.24 Remove Caffeine

The states:

- [ ] 8.25 Remove `@ReadRequired`
- [ ] 8.26 Remove `@WriteRequired`
- [ ] 8.27 Remove `StateInterceptor` and `ServiceUnavailableException`
- [ ] 8.28 Remove `SystemStateManager`
- [ ] 8.29 `ParsingStateManager` becomes a check of the date with the `Clock`

And the layer above them:

- [ ] 8.30 Merge the interface `FoldingRepository` with its one implementation

### 9. HTTP clients

- [ ] 9.1 The retry in `StatsSender` becomes Spring's own
- [ ] 9.2 `StatsSender` becomes `RestClient`
- [ ] 9.3 Remove the second request, which was for the old cache of Folding@Home
- [ ] 9.4 `PointsUrlBuilder` becomes `RestClient`'s URL templates
- [ ] 9.5 The same for `UnitsUrlBuilder`, and remove `StatsRequestUrl`
- [ ] 9.6 `StatsParser` becomes `RestClient`'s JSON mapping
- [ ] 9.7 Points and work units from the one request to `/user/<name>`
- [ ] 9.8 Up to 4 users in parallel, and one at a time after a `429`
- [ ] 9.9 Remove `EnvironmentVariableUtils`, as nothing uses it any more
- [ ] 9.10 `HttpLarsRetriever` becomes `RestClient`
- [ ] 9.11 Remove `LarsRetriever` and `LarsRetrieverImpl`, which only pass calls on
- [ ] 9.12 Remove `FoldingStatsRetriever` and `FoldingStatsRetrieverImpl`, for the same reason

The stubs in the production code:

- [ ] 9.13 Add the test server with the Folding@Home stub, and remove `StubbedPointsEndpoint`
- [ ] 9.14 Remove `StubbedUnitsEndpoint`
- [ ] 9.15 Move the LARS stub to it, and remove `StubbedLarsEndpoint`

### 10. Validation and parameters

`validate()` becomes Bean Validation. The format of an error stays the same until step 11:

- [ ] 10.1 `HardwareRequest`
- [ ] 10.2 `TeamRequest`
- [ ] 10.3 `UserRequest`
- [ ] 10.4 `UserChangeRequest`
- [ ] 10.5 `OffsetTcStatsRequest`, which has no validation today

The `INVALID` value and `get(String)` of each enum:

- [ ] 10.6 `HardwareMake`
- [ ] 10.7 `HardwareType`
- [ ] 10.8 `Category`
- [ ] 10.9 `Role`
- [ ] 10.10 `UserChangeState`, and remove `InvalidStateException`

Dates in URLs:

- [ ] 10.11 `YearDetails` and `InvalidYearException` become `Year`
- [ ] 10.12 `MonthDetails` and `InvalidMonthException` become `Month`
- [ ] 10.13 `DateDetails` and `InvalidDayException` become `LocalDate`
- [ ] 10.14 `DateValidator` and `OutOfRangeDayException` become one check in the history service
- [ ] 10.15 Remove `DateParser`

### 11. Errors

Each commit changes one handler of `GlobalExceptionHandler` to `ProblemDetail`, and the current UI where it reads that error. The handlers of the
exceptions in steps 8, 10 and 12 go with them.

- [ ] 11.1 `MethodArgumentTypeMismatchException`
- [ ] 11.2 `HttpMessageNotReadableException`
- [ ] 11.3 `MissingServletRequestParameterException`
- [ ] 11.4 `HttpMediaTypeNotSupportedException`
- [ ] 11.5 `NotFoundException`
- [ ] 11.6 `ValidationException`, and the errors of Bean Validation
- [ ] 11.7 `ConflictException`
- [ ] 11.8 `UsedByException`, which becomes a `ConflictException`
- [ ] 11.9 `InvalidPpdDataException`, which becomes a `ValidationException`
- [ ] 11.10 `ExternalConnectionException`, which has no handler today, becomes "Folding@Home not available"
- [ ] 11.11 Any other exception
- [ ] 11.12 `InvalidUrlHandler`
- [ ] 11.13 Remove `ErrorResponse`
- [ ] 11.14 `Responses` becomes `ResponseEntity`

### 12. Spring Security

- [ ] 12.1 `crypt()` in the query becomes `BCryptPasswordEncoder`, which reads the existing hashes
- [ ] 12.2 `SecurityInterceptor` becomes Spring Security's filter chain with Basic authentication, and access is denied by default
- [ ] 12.3 The login classes: `/login/admin` uses the same Basic authentication, and `admin.js` sends it as a header
- [ ] 12.4 `EncodingUtils` becomes `HttpHeaders.setBasicAuth`, as only tests use it by then

With 12.2 goes `InterceptorRegister`. The login classes of 12.3 are `LoginCredentials`, `DecodedLoginCredentials`, `UserAuthenticationResult`,
`InvalidLoginCredentialsException`, `ForbiddenException` and `UnauthorizedException`.

`crypt()` is also used by `system-users.sql`, to create the two accounts. That goes with the accounts themselves, in
commit 19.12.

### 13. API documentation

First, a test that the documentation is generated, as nothing checks that after 1.3:

- [ ] 13.1 An integration test that the OpenAPI document is available and lists every endpoint

`SwaggerConfiguration` stays. Each commit removes an interface with annotations, and keeps only those that add something:

- [ ] 13.2 `HardwareEndpoint`
- [ ] 13.3 `TeamEndpoint`
- [ ] 13.4 `UserEndpoint`
- [ ] 13.5 `UserChangeEndpoint`
- [ ] 13.6 `StandingsEndpoint`
- [ ] 13.7 `CompetitionEndpoint`
- [ ] 13.8 `HistoricStatsEndpoint`
- [ ] 13.9 `MonthlyResultEndpoint`
- [ ] 13.10 `LoginEndpoint`
- [ ] 13.11 `DebugEndpoint`
- [ ] 13.12 Remove the RAML, and its page and build step

## Part 2: new behaviour

### 14. Stints

- [ ] 14.1 The tables for stints, hourly rows and adjustments
- [ ] 14.2 The points calculation, with its tests, and not used yet
- [ ] 14.3 A new user starts a stint
- [ ] 14.4 The stats update writes the hourly rows of stints
- [ ] 14.5 A new username or passkey ends a stint
- [ ] 14.6 A new hardware or multiplier ends a stint
- [ ] 14.7 A new team ends a stint
- [ ] 14.8 Deleting a user ends a stint
- [ ] 14.9 Adjustments replace the offset by an admin
- [ ] 14.10 The standings read stints
- [ ] 14.11 The history of a user reads stints
- [ ] 14.12 The history of a team reads stints
- [ ] 14.13 Remove the initial stats
- [ ] 14.14 Remove the offset stats
- [ ] 14.15 Remove the total stats
- [ ] 14.16 Remove the retired users
- [ ] 14.17 Remove the old hourly stats
- [ ] 14.18 Remove Lombok, one commit for each group of classes that still uses it

### 15. Opening and closing a month

- [ ] 15.1 The `competition_months` table
- [ ] 15.2 Opening a month
- [ ] 15.3 Closing: store the results
- [ ] 15.4 Closing: update the hardware
- [ ] 15.5 Closing: apply the user changes for the next month
- [ ] 15.6 Continue after a restart or failure
- [ ] 15.7 Remove `TeamCompetitionScheduler`
- [ ] 15.8 Remove `UserStatsResetter`

### 16. Settings and categories

- [ ] 16.1 The settings table, filled from the environment variables at the first start
- [ ] 16.2 Title, links, logo and theme
- [ ] 16.3 Opening and closing times, from the next month
- [ ] 16.4 The features that a team can turn off
- [ ] 16.5 The categories table, which replaces the `Category` enum

### 17. New API and login

The old API stays next to it. Each commit has its own tests, with `RestTestClient`:

- [ ] 17.1 Sessions, and logging in as the superuser
- [ ] 17.2 Logging in with OIDC
- [ ] 17.3 Standings
- [ ] 17.4 History
- [ ] 17.5 Results
- [ ] 17.6 Hardware
- [ ] 17.7 Teams
- [ ] 17.8 Users
- [ ] 17.9 User changes
- [ ] 17.10 Adjustments
- [ ] 17.11 Settings and categories
- [ ] 17.12 The audit list

### 18. New UI: public pages

Each page comes with its Playwright tests:

- [ ] 18.1 React, TypeScript and Vite, with an empty page, and its lints and tests in the gate
- [ ] 18.2 The `ui-dev` container with live reload
- [ ] 18.3 The production image with Caddy
- [ ] 18.4 The layout, navigation, themes and error page
- [ ] 18.5 Standings, and the countdown during the break
- [ ] 18.6 History
- [ ] 18.7 Results

### 19. New UI: requests and admin pages

- [ ] 19.1 Logging in
- [ ] 19.2 Requesting a change
- [ ] 19.3 Managing hardware, including the import
- [ ] 19.4 Managing teams
- [ ] 19.5 Managing users
- [ ] 19.6 Approving requests
- [ ] 19.7 Adjusting points
- [ ] 19.8 Settings and categories
- [ ] 19.9 The audit list

Then what they replace:

- [ ] 19.10 Remove the old UI and its tests
- [ ] 19.11 Remove the old API, one commit for each controller with its part of the client library and tests
- [ ] 19.12 Remove the two Basic accounts, `system-users.sql` and the last `crypt()`

### 20. Old points

- [ ] 20.1 The import, tested with made-up data
- [ ] 20.2 A check of the result with the owner's backup, which is never committed

### 21. Release

- [ ] 21.1 Publish the backend image
- [ ] 21.2 Publish the frontend image
- [ ] 21.3 Publish the database image, if PostgreSQL's own isn't enough by then
- [ ] 21.4 `README.md`
- [ ] 21.5 `CONTRIBUTING.md`
