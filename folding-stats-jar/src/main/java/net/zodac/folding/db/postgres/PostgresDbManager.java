/*
 * BSD Zero Clause License
 *
 * Copyright (c) 2021-2027 zodac.net
 *
 * Permission to use, copy, modify, and/or distribute this software for any
 * purpose with or without fee is hereby granted.
 *
 * THE SOFTWARE IS PROVIDED "AS IS" AND THE AUTHOR DISCLAIMS ALL WARRANTIES
 * WITH REGARD TO THIS SOFTWARE INCLUDING ALL IMPLIED WARRANTIES OF
 * MERCHANTABILITY AND FITNESS. IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR ANY
 * SPECIAL, DIRECT, INDIRECT, OR CONSEQUENTIAL DAMAGES OR ANY DAMAGES
 * WHATSOEVER RESULTING FROM LOSS OF USE, DATA OR PROFITS, WHETHER IN AN
 * ACTION OF CONTRACT, NEGLIGENCE OR OTHER TORTIOUS ACTION, ARISING OUT OF OR
 * IN CONNECTION WITH THE USE OR PERFORMANCE OF THIS SOFTWARE.
 */

package net.zodac.folding.db.postgres;

import static net.zodac.folding.api.util.DateTimeConverterUtils.formatMonth;
import static net.zodac.folding.db.postgres.QueryExecutor.executeQuery;
import static net.zodac.folding.db.postgres.gen.Routines.crypt;
import static net.zodac.folding.db.postgres.gen.tables.Hardware.HARDWARE;
import static net.zodac.folding.db.postgres.gen.tables.MonthlyResults.MONTHLY_RESULTS;
import static net.zodac.folding.db.postgres.gen.tables.SystemUsers.SYSTEM_USERS;
import static net.zodac.folding.db.postgres.gen.tables.Teams.TEAMS;
import static net.zodac.folding.db.postgres.gen.tables.Users.USERS;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.month;
import static org.jooq.impl.DSL.year;

import java.math.BigDecimal;
import java.time.Month;
import java.time.Year;
import java.util.Collection;
import java.util.Optional;
import javax.sql.DataSource;
import net.zodac.folding.api.UserAuthenticationResult;
import net.zodac.folding.api.db.DbManager;
import net.zodac.folding.api.tc.Hardware;
import net.zodac.folding.api.tc.Team;
import net.zodac.folding.api.tc.User;
import net.zodac.folding.api.tc.change.UserChange;
import net.zodac.folding.api.tc.change.UserChangeState;
import net.zodac.folding.api.tc.result.MonthlyResult;
import net.zodac.folding.api.tc.stats.OffsetTcStats;
import net.zodac.folding.api.tc.stats.RetiredUserTcStats;
import net.zodac.folding.api.tc.stats.UserStats;
import net.zodac.folding.api.tc.stats.UserTcStats;
import net.zodac.folding.api.util.DateTimeUtils;
import net.zodac.folding.api.util.DecodedLoginCredentials;
import net.zodac.folding.api.util.LoggerName;
import net.zodac.folding.rest.api.tc.historic.HistoricStats;
import net.zodac.folding.rest.api.util.RestUtilConstants;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Implementation of {@link DbManager} for <b>PostgreSQL</b> databases.
 *
 * <p>
 * Uses <b>jOOQ</b> for code generation for the DB tables/schemas, rather than direct SQL queries. See existing methods for examples.
 *
 * @param dataSource    the {@link DataSource} for this instance
 * @param dateTimeUtils the {@link DateTimeUtils} to retrieve the current time
 */
public record PostgresDbManager(DataSource dataSource, DateTimeUtils dateTimeUtils) implements DbManager {

    private static final Logger SQL_LOGGER = LogManager.getLogger(LoggerName.SQL.get());
    private static final int SINGLE_RESULT = 1;

    /**
     * Creates an instance of {@link PostgresDbManager}.
     *
     * @param dataSource the {@link DataSource} for this instance
     * @return the created {@link PostgresDbManager}
     */
    public static PostgresDbManager create(final DataSource dataSource) {
        return create(dataSource, DateTimeUtils.create());
    }

    /**
     * Creates an instance of {@link PostgresDbManager} with its own clock, so that the current time can be controlled.
     *
     * @param dataSource    the {@link DataSource} for this instance
     * @param dateTimeUtils the {@link DateTimeUtils} to retrieve the current time
     * @return the created {@link PostgresDbManager}
     */
    public static PostgresDbManager create(final DataSource dataSource, final DateTimeUtils dateTimeUtils) {
        return new PostgresDbManager(dataSource, dateTimeUtils);
    }

    @Override
    public Hardware createHardware(final Hardware hardware) {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .insertInto(HARDWARE)
                .columns(
                HARDWARE.HARDWARE_NAME,
                HARDWARE.DISPLAY_NAME,
                HARDWARE.HARDWARE_MAKE,
                HARDWARE.HARDWARE_TYPE,
                HARDWARE.MULTIPLIER,
                HARDWARE.AVERAGE_PPD
            )
                .values(
                hardware.hardwareName(),
                hardware.displayName(),
                hardware.hardwareMake().toString(),
                hardware.hardwareType().toString(),
                BigDecimal.valueOf(hardware.multiplier()),
                BigDecimal.valueOf(hardware.averagePpd())
            )
                .returning(HARDWARE.HARDWARE_ID);
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            final int hardwareId = query
                .fetch()
                .getFirst()
                .getHardwareId();
            return Hardware.updateWithId(hardwareId, hardware);
        });
    }

    @Override
    public Collection<Hardware> getAllHardware() {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select()
                .from(HARDWARE)
                .orderBy(HARDWARE.HARDWARE_ID.asc());
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(HARDWARE)
                .stream()
                .map(RecordConverter::toHardware)
                .toList();
        });
    }

    @Override
    public Optional<Hardware> getHardware(final int hardwareId) {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select()
                .from(HARDWARE)
                .where(HARDWARE.HARDWARE_ID.equal(hardwareId));
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(HARDWARE)
                .stream()
                .map(RecordConverter::toHardware)
                .findAny();
        });
    }

    @Override
    public Hardware updateHardware(final Hardware hardwareToUpdate) {
        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .update(HARDWARE)
                .set(HARDWARE.HARDWARE_NAME, hardwareToUpdate.hardwareName())
                .set(HARDWARE.DISPLAY_NAME, hardwareToUpdate.displayName())
                .set(HARDWARE.HARDWARE_MAKE, hardwareToUpdate.hardwareMake().toString())
                .set(HARDWARE.HARDWARE_TYPE, hardwareToUpdate.hardwareType().toString())
                .set(HARDWARE.MULTIPLIER, BigDecimal.valueOf(hardwareToUpdate.multiplier()))
                .set(HARDWARE.AVERAGE_PPD, BigDecimal.valueOf(hardwareToUpdate.averagePpd()))
                .where(HARDWARE.HARDWARE_ID.equal(hardwareToUpdate.id()));
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });

        // The DB makes no change to this object, so we simply return the provided one
        return hardwareToUpdate;
    }

    @Override
    public void deleteHardware(final int hardwareId) {
        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .deleteFrom(HARDWARE)
                .where(HARDWARE.HARDWARE_ID.equal(hardwareId));
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });
    }

    @Override
    public Team createTeam(final Team team) {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .insertInto(TEAMS)
                .columns(TEAMS.TEAM_NAME, TEAMS.TEAM_DESCRIPTION, TEAMS.FORUM_LINK)
                .values(team.teamName(), team.teamDescription(), team.forumLink())
                .returning(TEAMS.TEAM_ID);
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            final int teamId = query
                .fetch()
                .getFirst()
                .getTeamId();
            return Team.updateWithId(teamId, team);
        });
    }

    @Override
    public Collection<Team> getAllTeams() {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select()
                .from(TEAMS)
                .orderBy(TEAMS.TEAM_ID.asc());
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(TEAMS)
                .stream()
                .map(RecordConverter::toTeam)
                .toList();
        });
    }

    @Override
    public Optional<Team> getTeam(final int teamId) {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select()
                .from(TEAMS)
                .where(TEAMS.TEAM_ID.equal(teamId));
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(TEAMS)
                .stream()
                .map(RecordConverter::toTeam)
                .findAny();
        });
    }

    @Override
    public Team updateTeam(final Team teamToUpdate) {
        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .update(TEAMS)
                .set(TEAMS.TEAM_NAME, teamToUpdate.teamName())
                .set(TEAMS.TEAM_DESCRIPTION, teamToUpdate.teamDescription())
                .set(TEAMS.FORUM_LINK, teamToUpdate.forumLink())
                .where(TEAMS.TEAM_ID.equal(teamToUpdate.id()));
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });

        // The DB makes no change to this object, so we simply return the provided one
        return teamToUpdate;
    }

    @Override
    public void deleteTeam(final int teamId) {
        SQL_LOGGER.info("Deleting team {} from DB", teamId);
        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .deleteFrom(TEAMS)
                .where(TEAMS.TEAM_ID.equal(teamId));
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });
    }

    @Override
    public User createUser(final User user) {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .insertInto(USERS)
                .columns(
                USERS.FOLDING_USERNAME,
                USERS.DISPLAY_USERNAME,
                USERS.PASSKEY,
                USERS.CATEGORY,
                USERS.PROFILE_LINK,
                USERS.LIVE_STATS_LINK,
                USERS.HARDWARE_ID,
                USERS.TEAM_ID,
                USERS.IS_CAPTAIN
            )
                .values(
                user.foldingUserName(),
                user.displayName(),
                user.passkey(),
                user.category().toString(),
                user.profileLink(),
                user.liveStatsLink(),
                user.hardware().id(),
                user.team().id(),
                user.role().isCaptain()
            )
                .returning(USERS.USER_ID);
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            final int userId = query
                .fetch()
                .getFirst()
                .getUserId();
            return User.updateWithId(userId, user);
        });
    }

    @Override
    public Collection<User> getAllUsers() {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select()
                .from(USERS)
                .leftJoin(HARDWARE)
                .on(USERS.HARDWARE_ID.equal(HARDWARE.HARDWARE_ID))
                .leftJoin(TEAMS)
                .on(USERS.TEAM_ID.equal(TEAMS.TEAM_ID))
                .orderBy(USERS.USER_ID.asc());
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .stream()
                .map(RecordConverter::toUser)
                .toList();
        });
    }

    @Override
    public Optional<User> getUser(final int userId) {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select()
                .from(USERS)
                .leftJoin(HARDWARE)
                .on(USERS.HARDWARE_ID.equal(HARDWARE.HARDWARE_ID))
                .leftJoin(TEAMS)
                .on(USERS.TEAM_ID.equal(TEAMS.TEAM_ID))
                .where(USERS.USER_ID.equal(userId));
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .stream()
                .map(RecordConverter::toUser)
                .findAny();
        });
    }

    @Override
    public User updateUser(final User userToUpdate) {
        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .update(USERS)
                .set(USERS.FOLDING_USERNAME, userToUpdate.foldingUserName())
                .set(USERS.DISPLAY_USERNAME, userToUpdate.displayName())
                .set(USERS.PASSKEY, userToUpdate.passkey())
                .set(USERS.CATEGORY, userToUpdate.category().toString())
                .set(USERS.PROFILE_LINK, userToUpdate.profileLink())
                .set(USERS.LIVE_STATS_LINK, userToUpdate.liveStatsLink())
                .set(USERS.HARDWARE_ID, userToUpdate.hardware().id())
                .set(USERS.TEAM_ID, userToUpdate.team().id())
                .set(USERS.IS_CAPTAIN, userToUpdate.role().isCaptain())
                .where(USERS.USER_ID.equal(userToUpdate.id()));
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });

        // The DB makes no change to this object, so we simply return the provided one
        return userToUpdate;
    }

    @Override
    public void deleteUser(final int userId) {
        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .deleteFrom(USERS)
                .where(USERS.USER_ID.equal(userId));
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });
    }

    @Override
    public UserChange createUserChange(final UserChange userChange) {
        return new UserChangeQueries(dataSource, dateTimeUtils).createUserChange(userChange);
    }

    @Override
    public Collection<UserChange> getAllUserChanges(final Collection<UserChangeState> states, final long numberOfMonths) {
        return new UserChangeQueries(dataSource, dateTimeUtils).getAllUserChanges(states, numberOfMonths);
    }

    @Override
    public Optional<UserChange> getUserChange(final int userChangeId) {
        return new UserChangeQueries(dataSource, dateTimeUtils).getUserChange(userChangeId);
    }

    @Override
    public UserChange updateUserChange(final UserChange userChangeToUpdate) {
        return new UserChangeQueries(dataSource, dateTimeUtils).updateUserChange(userChangeToUpdate);
    }

    @Override
    public UserTcStats createHourlyTcStats(final UserTcStats userTcStats) {
        return new StatsQueries(dataSource, dateTimeUtils).createHourlyTcStats(userTcStats);
    }

    @Override
    public Optional<UserTcStats> getHourlyTcStats(final int userId) {
        return new StatsQueries(dataSource, dateTimeUtils).getHourlyTcStats(userId);
    }

    @Override
    public Collection<HistoricStats> getHistoricStatsHourly(final int userId, final Year year, final Month month, final int day) {
        return new HistoricStatsQueries(dataSource).getHistoricStatsHourly(userId, year, month, day);
    }

    @Override
    public Collection<HistoricStats> getHistoricStatsDaily(final int userId, final Year year, final Month month) {
        return new HistoricStatsQueries(dataSource).getHistoricStatsDaily(userId, year, month);
    }

    @Override
    public Collection<HistoricStats> getHistoricStatsMonthly(final int userId, final Year year) {
        return new HistoricStatsQueries(dataSource).getHistoricStatsMonthly(userId, year);
    }

    @Override
    public UserStats createInitialStats(final UserStats userStats) {
        return new StatsQueries(dataSource, dateTimeUtils).createInitialStats(userStats);
    }

    @Override
    public Optional<UserStats> getInitialStats(final int userId) {
        return new StatsQueries(dataSource, dateTimeUtils).getInitialStats(userId);
    }

    @Override
    public UserStats createTotalStats(final UserStats userStats) {
        return new StatsQueries(dataSource, dateTimeUtils).createTotalStats(userStats);
    }

    @Override
    public Optional<UserStats> getTotalStats(final int userId) {
        return new StatsQueries(dataSource, dateTimeUtils).getTotalStats(userId);
    }

    @Override
    public OffsetTcStats createOrUpdateOffsetStats(final int userId, final OffsetTcStats offsetTcStats) {
        return new StatsQueries(dataSource, dateTimeUtils).createOrUpdateOffsetStats(userId, offsetTcStats);
    }

    @Override
    public Optional<OffsetTcStats> getOffsetStats(final int userId) {
        return new StatsQueries(dataSource, dateTimeUtils).getOffsetStats(userId);
    }

    @Override
    public void deleteOffsetStats(final int userId) {
        new StatsQueries(dataSource, dateTimeUtils).deleteOffsetStats(userId);
    }

    @Override
    public void deleteAllOffsetStats() {
        new StatsQueries(dataSource, dateTimeUtils).deleteAllOffsetStats();
    }

    @Override
    public RetiredUserTcStats createRetiredUserStats(final RetiredUserTcStats retiredUserTcStats) {
        return new StatsQueries(dataSource, dateTimeUtils).createRetiredUserStats(retiredUserTcStats);
    }

    @Override
    public Collection<RetiredUserTcStats> getAllRetiredUserStats() {
        return new StatsQueries(dataSource, dateTimeUtils).getAllRetiredUserStats();
    }

    @Override
    public void deleteAllRetiredUserStats() {
        new StatsQueries(dataSource, dateTimeUtils).deleteAllRetiredUserStats();
    }

    @Override
    public MonthlyResult createMonthlyResult(final MonthlyResult monthlyResult) {
        SQL_LOGGER.debug("Persisting monthly result for {}/{}",
            () -> monthlyResult.utcTimestamp().getYear(),
            () -> formatMonth(monthlyResult.utcTimestamp().getMonth())
        );

        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .insertInto(MONTHLY_RESULTS)
                .columns(MONTHLY_RESULTS.UTC_TIMESTAMP, MONTHLY_RESULTS.JSON_RESULT)
                .values(monthlyResult.utcTimestamp(), RestUtilConstants.JSON_MAPPER.writeValueAsString(monthlyResult));

            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });

        // The DB makes no change to this object, so we simply return the provided one
        return monthlyResult;
    }

    @Override
    public Optional<MonthlyResult> getMonthlyResult(final Month month, final Year year) {
        SQL_LOGGER.debug("Retrieving monthly result for {}/{}", () -> year, () -> formatMonth(month));

        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select(MONTHLY_RESULTS.JSON_RESULT)
                .from(MONTHLY_RESULTS)
                .where(year(MONTHLY_RESULTS.UTC_TIMESTAMP).equal(year.getValue()))
                .and(month(MONTHLY_RESULTS.UTC_TIMESTAMP).equal(month.getValue()))
                .orderBy(MONTHLY_RESULTS.UTC_TIMESTAMP.desc())
                .limit(SINGLE_RESULT);

            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(MONTHLY_RESULTS)
                .stream()
                .map(RecordConverter::toMonthlyResult)
                .findAny();
        });
    }

    @Override
    public UserAuthenticationResult authenticateSystemUser(final DecodedLoginCredentials decodedLoginCredentials) {
        SQL_LOGGER.debug("Checking if supplied username '{}' and password is valid user, then returning roles", decodedLoginCredentials.username());

        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select(
                field(crypt(decodedLoginCredentials.password(), SYSTEM_USERS.USER_PASSWORD_HASH.getValue(
                queryContext
                .select()
                .from(SYSTEM_USERS)
                .where(SYSTEM_USERS.USER_NAME.equalIgnoreCase(decodedLoginCredentials.username()))
                .fetch()
                .into(SYSTEM_USERS)
                .stream()
                .findAny()
                .orElse(SYSTEM_USERS.newRecord())
            )
            ).equal(SYSTEM_USERS.USER_PASSWORD_HASH)).as("is_password_match"),
                SYSTEM_USERS.USER_NAME,
                SYSTEM_USERS.ROLES
            )
                .from(SYSTEM_USERS)
                .where(SYSTEM_USERS.USER_NAME.equal(decodedLoginCredentials.username()));
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .stream()
                .map(RecordConverter::toSystemUserAuthentication)
                .findAny()
                .orElse(UserAuthenticationResult.userDoesNotExist());
        });
    }
}
