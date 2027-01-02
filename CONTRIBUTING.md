# Developing folding-stats

- [Java](#java)
- [Docker](#docker)
    - [Docker Containers](#containers)
- [Database Management](#database-management)
    - [Adding Support for Another Database](#adding-support-for-another-database)
    - [Database Querying With jOOQ](#database-querying-with-jooq)
- [Tests](#tests)
    - [Available Tests](#available-tests)
        - [Unit Tests](#unit-tests)
        - [Integration Tests](#integration-tests)
        - [Performance Tests](#performance-tests)
            - [Hardware](#hardware)
        - [UI Tests](#ui-tests)
    - [Running Tests](#running-tests)
- [Linters](#linters)
    - [Available Linters](#available-linters)
        - [CheckStyle](#checkstyle)
        - [JavaDoc](#javadoc)
        - [License Check](#license-check)
        - [PiTest](#pitest)
        - [PMD](#pmd)
        - [SpotBugs](#spotbugs)
    - [Running Linters](#running-linters)
- [Updating Versions](#updating-versions)
- [Claude Code Sandbox](#claude-code-sandbox)

## Java

The linters' rules and the scripts that run them are shared, and come from a submodule:

```bash
git submodule update --init
```

The Java and Maven versions are `java-release` and `maven-release` in `pom.xml`. Everything else about the build comes from `parent-pom`.

## Docker

### Containers

## Database Management

### Adding Support for Another Database

Since the system is containerised, it is possible to swap out the default PostgreSQL DB for an alternative. The steps required for this are:

- Update docker-compose.yml:
    - Remove the PostgreSQL DB `postgres` container
    - Add the new DB container (if containerised)
    - Update the `backend` container environment variables for "Database configuration"
- Add support for the new DB container in code:
    - Implement the *DbManager.java* interface, with code stored in the `folding-stats-rest/src/main/java/net/zodac/folding/db/<DB_NAME>` package
    - Update *DatabaseType.java* with an Enum for the new DB name
    - Update *DbManagerRetriever.java* with a new SWITCH condition for the DB name
    - Optionally, use the instructions in --> jooQ Database Access <-- to run jOOQ code generation for easier SQL query building

### Database Querying With jOOQ

We use **jOOQ** for generating PostgreSQL queries (as seen in *PostgresDbManager.java*). We use **jOOQ** code generation to generate files to make SQL
query building simpler and able to conform to schemas. This requires a few steps when the DB changes:

- Start the test containers (--> "Executing tests" <-- )
- Update the `docker/postgres/jooq/jooq-config.xml` file with the DB connection properties if not using the default
- Run the `generate.bat` batch file, which will generate the schemas (starting in a directory named `net`)
- Traverse the `net` directory until you get to `gen` (full path is `net/zodac/folding/db/postgres/gen`)
- Move the `gen` directory and all contents into `folding-stats/folding-stats-rest/src/main/java/net/zodac/folding/db/postgres`
    - Overwrite any existing files (or delete beforehand)

Once this is done, it will be possible to reference the DB tables/fields/schema from *PostgresDbManager.java* to help with SQL query generation.

## Tests

### Available Tests

#### Unit Tests

#### Integration Tests

#### Performance Tests

##### Hardware

| Test Case       | Number Of Users | Max Permitted Time |
|-----------------|-----------------|--------------------|
| GET All (empty) | 1               | 100ms              |

#### UI Tests

### Running Tests

This runs every test and linter in the same containers as the CI, so it needs only Docker. It starts the containers of `docker-compose-dev.yml`, and
removes them afterwards:

```bash
.github/scripts/lint_and_tests.sh java
```

## Linters

### Available Linters

#### CheckStyle

#### JavaDoc

#### License Check

#### PiTest

#### PMD

#### SpotBugs

### Running Linters

Every check of the CI, or only the ones that are given:

```bash
.github/scripts/lint_and_tests.sh
.github/scripts/lint_and_tests.sh docker:hadolint javascript markdown shell workflows
```

With `--list`, it shows the available checks. The project's own settings are in [code-quality-config-overrides](./code-quality-config-overrides/README.md).

## Updating Versions

This is done every month by the CI, but can also be run by hand. Run the checks afterwards:

```bash
.github/scripts/update_dependency_versions.sh
```

## Claude Code Sandbox

To run Claude Code in a Docker sandbox with the project's tools, load the [ai-sandbox](https://github.com/zodac/ai-sandbox) submodule, then use the
`Claude Sandbox` run configuration in IntelliJ, or:

```bash
git submodule update --init ai-sandbox
ai-sandbox/sandbox.sh
```

Its settings are in `ai-sandbox-configuration`.
