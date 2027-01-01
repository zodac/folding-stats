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
import static net.zodac.folding.db.postgres.gen.tables.UserTcStatsHourly.USER_TC_STATS_HOURLY;
import static org.jooq.impl.DSL.day;
import static org.jooq.impl.DSL.hour;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.month;
import static org.jooq.impl.DSL.year;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.Year;
import java.util.ArrayList;
import java.util.Collection;
import javax.sql.DataSource;
import net.zodac.folding.api.tc.User;
import net.zodac.folding.api.tc.stats.UserTcStats;
import net.zodac.folding.api.util.DateTimeConverterUtils;
import net.zodac.folding.api.util.LoggerName;
import net.zodac.folding.rest.api.tc.historic.HistoricStats;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The queries of {@link PostgresDbManager} for the {@link HistoricStats}.
 *
 * @param dataSource the {@link DataSource} to query
 */
record HistoricStatsQueries(DataSource dataSource) {

    private static final Logger SQL_LOGGER = LogManager.getLogger(LoggerName.SQL.get());
    private static final int SINGLE_RESULT = 1;

    /**
     * Retrieves the {@link HistoricStats} for a given {@link User} ID for a specific {@code day}/{@link Month}/{@link Year}.
     *
     * @param userId the ID of the {@link User} whose {@link HistoricStats} are to be retrieved
     * @param year   the {@link Year} of the {@link HistoricStats}
     * @param month  the {@link Month} of the {@link HistoricStats}
     * @param day    the day of the {@link Month} of the {@link HistoricStats}
     * @return the hourly {@link HistoricStats} for the {@link User} for the given {@code day}
     */
    Collection<HistoricStats> getHistoricStatsHourly(final int userId, final Year year, final Month month, final int day) {
        SQL_LOGGER.info("Getting historic hourly user TC stats for {}/{}/{} for user {}", () -> year, () -> formatMonth(month),
            () -> day, () -> userId);

        final String selectSqlStatement = """
            SELECT
                MAX(utc_timestamp) AS hourly_timestamp,
                MAX(tc_points) AS total_points,
                MAX(tc_points_multiplied) AS total_points_multiplied,
                MAX(tc_units) AS total_units,
                COALESCE(MAX(tc_points) - LAG(MAX(tc_points)) OVER (ORDER BY MIN(utc_timestamp)), 0) AS diff_points,
                COALESCE(MAX(tc_points_multiplied) - LAG(MAX(tc_points_multiplied)) OVER (ORDER BY MIN(utc_timestamp)), 0) AS diff_points_multiplied,
                COALESCE(MAX(tc_units) - LAG(MAX(tc_units)) OVER (ORDER BY MIN(utc_timestamp)), 0) AS diff_units
             FROM user_tc_stats_hourly
             WHERE
                utc_timestamp BETWEEN ? AND ?
             AND
                user_id = ?
             GROUP BY EXTRACT(HOUR FROM utc_timestamp)
             ORDER BY EXTRACT(HOUR FROM utc_timestamp) ASC;
            """;

        try (final Connection connection = dataSource.getConnection();
            final PreparedStatement preparedStatement = connection.prepareStatement(selectSqlStatement)) {

            preparedStatement.setObject(1, DateTimeConverterUtils.getLocalDateTimeOf(year, month, day, 0, 0, 0));
            preparedStatement.setObject(2, DateTimeConverterUtils.getLocalDateTimeOf(year, month, day, 23, 59, 59));
            preparedStatement.setInt(3, userId);

            SQL_LOGGER.debug("Executing prepared statement: '{}'", preparedStatement);
            try (final ResultSet resultSet = preparedStatement.executeQuery()) {

                final Collection<HistoricStats> userStats = new ArrayList<>();

                // First entry will be zeroed, so we need to manually get the first hour's stats for the user
                if (resultSet.next()) {
                    final UserTcStats totalTcStats = UserTcStats.create(
                        userId,
                        DateTimeConverterUtils.toTimestamp(getUtcDateTime(resultSet)),
                        resultSet.getLong("total_points"),
                        resultSet.getLong("total_points_multiplied"),
                        resultSet.getInt("total_units")
                    );
                    final UserTcStats userTcStats = totalTcStats.subtract(getLastTcStatsBeforeDay(userId, year, month, day));

                    userStats.add(
                        HistoricStats.create(
                        getUtcDateTime(resultSet),
                        userTcStats.points(),
                        userTcStats.multipliedPoints(),
                        userTcStats.units()
                    )
                    );
                }

                // All remaining entries will be diff-ed from the previous entry
                while (resultSet.next()) {
                    userStats.add(
                        HistoricStats.create(
                        getUtcDateTime(resultSet),
                        resultSet.getLong("diff_points"),
                        resultSet.getLong("diff_points_multiplied"),
                        resultSet.getInt("diff_units")
                    )
                    );
                }

                return userStats;
            }
        } catch (final DatabaseConnectionException e) {
            SQL_LOGGER.warn("Unable to get the stats for the first hour of {}/{}/{} for user {}", year, formatMonth(month), day, userId);
            throw e;
        } catch (final SQLException e) {
            throw new DatabaseConnectionException("Error opening connection to the DB", e);
        }
    }

    // The DB has UTC times without a time zone. A java.sql.Timestamp would be converted using the time zone of the JVM, so cannot be used here
    private static LocalDateTime getUtcDateTime(final ResultSet resultSet) throws SQLException {
        return resultSet.getObject("hourly_timestamp", LocalDateTime.class);
    }

    // The stats are a running total for the month, so anything from an earlier month is not included
    private UserTcStats getLastTcStatsBeforeDay(final int userId, final Year year, final Month month, final int day) {
        SQL_LOGGER.debug("Getting last TC stats for user {} in the month before {}/{}/{}", userId, year.getValue(), month.getValue(), day);

        return executeQuery(dataSource, queryContext -> {
            final LocalDateTime startOfMonth = DateTimeConverterUtils.getLocalDateTimeOf(year, month);
            final LocalDateTime startOfDay = DateTimeConverterUtils.getLocalDateTimeOf(year, month, day, 0, 0, 0);

            final var query = queryContext
                .select()
                .from(USER_TC_STATS_HOURLY)
                .where(USER_TC_STATS_HOURLY.UTC_TIMESTAMP.greaterOrEqual(startOfMonth))
                .and(USER_TC_STATS_HOURLY.UTC_TIMESTAMP.lessThan(startOfDay))
                .and(USER_TC_STATS_HOURLY.USER_ID.equal(userId))
                .orderBy(USER_TC_STATS_HOURLY.UTC_TIMESTAMP.desc())
                .limit(SINGLE_RESULT);
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(USER_TC_STATS_HOURLY)
                .stream()
                .map(RecordConverter::toUserTcStats)
                .findAny()
                .orElse(UserTcStats.empty(userId));
        });
    }

    /**
     * Retrieves the {@link HistoricStats} for a given {@link User} ID for a specific {@link Month}/{@link Year}.
     *
     * @param userId the ID of the {@link User} whose {@link HistoricStats} are to be retrieved
     * @param year   the {@link Year} of the {@link HistoricStats}
     * @param month  the {@link Month} of the {@link HistoricStats}
     * @return the daily {@link HistoricStats} for the {@link User} for the given {@link Month}
     */
    Collection<HistoricStats> getHistoricStatsDaily(final int userId, final Year year, final Month month) {
        SQL_LOGGER.info("Getting historic daily user TC stats for {}/{} for user {}", () -> formatMonth(month), () -> year, () -> userId);

        // TODO: Convert to jOOQ
        final String selectSqlStatement = """
            SELECT utc_timestamp::DATE AS daily_timestamp,
                COALESCE(MAX(tc_points) - LAG(MAX(tc_points)) OVER (ORDER BY MIN(utc_timestamp)), 0) AS diff_points,
                COALESCE(MAX(tc_points_multiplied) - LAG(MAX(tc_points_multiplied)) OVER (ORDER BY MIN(utc_timestamp)), 0) AS diff_points_multiplied,
                COALESCE(MAX(tc_units) - LAG(MAX(tc_units)) OVER (ORDER BY MIN(utc_timestamp)), 0) AS diff_units
             FROM user_tc_stats_hourly
             WHERE
                EXTRACT(MONTH FROM utc_timestamp) = ?
             AND
                EXTRACT(YEAR FROM utc_timestamp) = ?
             AND
                user_id = ?
             GROUP BY utc_timestamp::DATE
             ORDER BY utc_timestamp::DATE ASC;
            """;

        try (final Connection connection = dataSource.getConnection();
            final PreparedStatement preparedStatement = connection.prepareStatement(selectSqlStatement)) {

            preparedStatement.setInt(1, month.getValue());
            preparedStatement.setInt(2, year.getValue());
            preparedStatement.setInt(3, userId);

            SQL_LOGGER.debug("Executing prepared statement: '{}'", preparedStatement);
            try (final ResultSet resultSet = preparedStatement.executeQuery()) {

                final Collection<HistoricStats> userStats = new ArrayList<>();

                // First entry will be zeroed, so we need to manually get the first day's stats for the user
                if (resultSet.next()) {
                    retrieveFirstEntry(userId, month, resultSet, userStats);
                }

                // All remaining entries will be diff-ed from the previous entry
                while (resultSet.next()) {
                    userStats.add(
                        HistoricStats.create(
                        resultSet.getObject("daily_timestamp", LocalDate.class).atStartOfDay(),
                        resultSet.getLong("diff_points"),
                        resultSet.getLong("diff_points_multiplied"),
                        resultSet.getInt("diff_units")
                    )
                    );
                }

                return userStats;
            }
        } catch (final SQLException e) {
            throw new DatabaseConnectionException("Error opening connection to the DB", e);
        }
    }

    private void retrieveFirstEntry(final int userId, final Month month, final ResultSet resultSet, final Collection<? super HistoricStats> userStats)
        throws SQLException {
        final LocalDateTime localDateTime = resultSet.getObject("daily_timestamp", LocalDate.class).atStartOfDay();
        final UserTcStats userTcStats = getTcStatsForFirstDayOfMonth(localDateTime, userId);

        if (userTcStats.isEmpty()) {
            SQL_LOGGER.warn("Error getting historic stats for first day of {} for user with ID {}", formatMonth(month),
                userId);
        } else {
            userStats.add(
                HistoricStats.create(
                localDateTime,
                userTcStats.points(),
                userTcStats.multipliedPoints(),
                userTcStats.units()
            )
            );
        }
    }

    /**
     * Retrieves the {@link HistoricStats} for a given {@link User} ID for a specific {@link Year}.
     *
     * @param userId the ID of the {@link User} whose {@link HistoricStats} are to be retrieved
     * @param year   the {@link Year} of the {@link HistoricStats}
     * @return the monthly {@link HistoricStats} for the {@link User} for the given {@link Year}
     */
    Collection<HistoricStats> getHistoricStatsMonthly(final int userId, final Year year) {
        SQL_LOGGER.debug("Getting historic monthly user TC stats for {} for user {}", year, userId);

        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select(
                max(USER_TC_STATS_HOURLY.UTC_TIMESTAMP).as(USER_TC_STATS_HOURLY.UTC_TIMESTAMP.getName()),
                max(USER_TC_STATS_HOURLY.TC_POINTS).as(USER_TC_STATS_HOURLY.TC_POINTS.getName()),
                max(USER_TC_STATS_HOURLY.TC_POINTS_MULTIPLIED).as(USER_TC_STATS_HOURLY.TC_POINTS_MULTIPLIED.getName()),
                max(USER_TC_STATS_HOURLY.TC_UNITS).as(USER_TC_STATS_HOURLY.TC_UNITS.getName())
            )
                .from(USER_TC_STATS_HOURLY)
                .where(year(USER_TC_STATS_HOURLY.UTC_TIMESTAMP).equal(year.getValue()))
                .and(USER_TC_STATS_HOURLY.USER_ID.equal(userId))
                .groupBy(month(USER_TC_STATS_HOURLY.UTC_TIMESTAMP).cast(int.class))
                .orderBy(month(USER_TC_STATS_HOURLY.UTC_TIMESTAMP).cast(int.class).asc());
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.fetch()
                .into(USER_TC_STATS_HOURLY)
                .stream()
                .map(RecordConverter::toHistoricStats)
                .toList();
        });
    }

    private UserTcStats getTcStatsForFirstDayOfMonth(final LocalDateTime localDateTime, final int userId) {
        SQL_LOGGER.debug("Getting TC stats for user {} on {}", userId, localDateTime);

        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select()
                .from(USER_TC_STATS_HOURLY)
                .where(day(USER_TC_STATS_HOURLY.UTC_TIMESTAMP).equal(localDateTime.getDayOfMonth()))
                .and(month(USER_TC_STATS_HOURLY.UTC_TIMESTAMP).equal(localDateTime.getMonth().getValue()))
                .and(year(USER_TC_STATS_HOURLY.UTC_TIMESTAMP).equal(localDateTime.getYear()))
                .and(USER_TC_STATS_HOURLY.USER_ID.equal(userId))
                .orderBy(hour(USER_TC_STATS_HOURLY.UTC_TIMESTAMP).desc())
                .limit(SINGLE_RESULT);
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(USER_TC_STATS_HOURLY)
                .stream()
                .map(RecordConverter::toUserTcStats)
                .findAny()
                .orElse(UserTcStats.empty(userId));
        });
    }
}
