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

import static net.zodac.folding.db.postgres.QueryExecutor.executeQuery;
import static net.zodac.folding.db.postgres.gen.tables.RetiredUserStats.RETIRED_USER_STATS;
import static net.zodac.folding.db.postgres.gen.tables.UserInitialStats.USER_INITIAL_STATS;
import static net.zodac.folding.db.postgres.gen.tables.UserOffsetTcStats.USER_OFFSET_TC_STATS;
import static net.zodac.folding.db.postgres.gen.tables.UserTcStatsHourly.USER_TC_STATS_HOURLY;
import static net.zodac.folding.db.postgres.gen.tables.UserTotalStats.USER_TOTAL_STATS;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;
import javax.sql.DataSource;
import net.zodac.folding.common.util.DateTimeConverterUtils;
import net.zodac.folding.common.util.DateTimeUtils;
import net.zodac.folding.common.util.LoggerName;
import net.zodac.folding.competition.OffsetTcStats;
import net.zodac.folding.competition.RetiredUserTcStats;
import net.zodac.folding.competition.UserTcStats;
import net.zodac.folding.foldingathome.UserStats;
import net.zodac.folding.user.User;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The queries of {@link PostgresDbManager} for the stats of users.
 *
 * @param dataSource    the {@link DataSource} to query
 * @param dateTimeUtils the {@link DateTimeUtils} to retrieve the current time
 */
record StatsQueries(DataSource dataSource, DateTimeUtils dateTimeUtils) {

    private static final Logger SQL_LOGGER = LogManager.getLogger(LoggerName.SQL.get());
    private static final int SINGLE_RESULT = 1;

    /**
     * Creates a {@link UserTcStats} for a {@link User}'s {@code Team Competition} stats for a specific hour.
     *
     * @param userTcStats the {@link UserTcStats} to be created
     * @return the created {@link UserTcStats}
     */
    UserTcStats createHourlyTcStats(final UserTcStats userTcStats) {
        SQL_LOGGER.debug("Inserting TC stats for user ID: {}", userTcStats.userId());

        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .insertInto(USER_TC_STATS_HOURLY)
                .columns(
                USER_TC_STATS_HOURLY.USER_ID,
                USER_TC_STATS_HOURLY.UTC_TIMESTAMP,
                USER_TC_STATS_HOURLY.TC_POINTS,
                USER_TC_STATS_HOURLY.TC_POINTS_MULTIPLIED,
                USER_TC_STATS_HOURLY.TC_UNITS
            )
                .values(
                userTcStats.userId(),
                DateTimeConverterUtils.toUtcLocalDateTime(userTcStats.timestamp()),
                userTcStats.points(),
                userTcStats.multipliedPoints(),
                userTcStats.units()
            )
                .onConflict(USER_TC_STATS_HOURLY.USER_ID, USER_TC_STATS_HOURLY.UTC_TIMESTAMP)
                .doUpdate()
                .set(USER_TC_STATS_HOURLY.TC_POINTS, userTcStats.points())
                .set(USER_TC_STATS_HOURLY.TC_POINTS_MULTIPLIED, userTcStats.multipliedPoints())
                .set(USER_TC_STATS_HOURLY.TC_UNITS, userTcStats.units());
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });

        // The DB makes no change to this object, so we simply return the provided one
        return userTcStats;
    }

    /**
     * Retrieves the latest {@link UserTcStats} for the provided {@link User}.
     *
     * @param userId the ID of the {@link User} whose {@link UserTcStats} are to be retrieved
     * @return an {@link Optional} of the retrieved {@link UserTcStats}
     */
    Optional<UserTcStats> getHourlyTcStats(final int userId) {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select(
                USER_TC_STATS_HOURLY.USER_ID,
                USER_TC_STATS_HOURLY.UTC_TIMESTAMP,
                USER_TC_STATS_HOURLY.TC_POINTS,
                USER_TC_STATS_HOURLY.TC_POINTS_MULTIPLIED,
                USER_TC_STATS_HOURLY.TC_UNITS
            )
                .from(USER_TC_STATS_HOURLY)
                .where(USER_TC_STATS_HOURLY.USER_ID.equal(userId))
                .orderBy(USER_TC_STATS_HOURLY.UTC_TIMESTAMP.desc())
                .limit(SINGLE_RESULT);
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(USER_TC_STATS_HOURLY)
                .stream()
                .map(RecordConverter::toUserTcStats)
                .findAny();
        });
    }

    /**
     * Creates a {@link UserStats} for the initial stats for the provided {@link User} at the start of the monitoring period.
     *
     * @param userStats the {@link UserStats} to be created
     * @return the created {@link UserStats}
     */
    UserStats createInitialStats(final UserStats userStats) {
        SQL_LOGGER.debug("Inserting initial stats for user {} to DB", userStats.userId());

        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .insertInto(USER_INITIAL_STATS)
                .columns(
                USER_INITIAL_STATS.USER_ID,
                USER_INITIAL_STATS.UTC_TIMESTAMP,
                USER_INITIAL_STATS.INITIAL_POINTS,
                USER_INITIAL_STATS.INITIAL_UNITS
            )
                .values(
                userStats.userId(),
                DateTimeConverterUtils.toUtcLocalDateTime(userStats.timestamp()),
                userStats.points(),
                userStats.units())
                .onConflict(USER_INITIAL_STATS.USER_ID, USER_INITIAL_STATS.UTC_TIMESTAMP)
                .doUpdate()
                .set(USER_INITIAL_STATS.INITIAL_POINTS, userStats.points())
                .set(USER_INITIAL_STATS.INITIAL_UNITS, userStats.units());
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });

        return userStats;
    }

    /**
     * Retrieves the initial {@link UserStats} for the provided {@link User} ID.
     *
     * @param userId the ID of the {@link User} whose {@link UserStats} are to be retrieved
     * @return an {@link Optional} of the retrieved {@link UserStats}
     */
    Optional<UserStats> getInitialStats(final int userId) {
        SQL_LOGGER.debug("Getting initial stats for user ID: {}", userId);

        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select()
                .from(USER_INITIAL_STATS)
                .where(USER_INITIAL_STATS.USER_ID.equal(userId))
                .orderBy(USER_INITIAL_STATS.UTC_TIMESTAMP.desc())
                .limit(SINGLE_RESULT);
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(USER_INITIAL_STATS)
                .stream()
                .map(RecordConverter::toUserStats)
                .findAny();
        });
    }

    /**
     * Deletes the initial {@link UserStats} for a {@link User} with the provided ID.
     *
     * @param userId the ID of the {@link User} whose initial {@link UserStats} are to be deleted
     */
    void deleteInitialStats(final int userId) {
        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .deleteFrom(USER_INITIAL_STATS)
                .where(USER_INITIAL_STATS.USER_ID.equal(userId));
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });
    }

    /**
     * Deletes the initial {@link UserStats} of all {@link User}s.
     */
    void deleteAllInitialStats() {
        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .deleteFrom(USER_INITIAL_STATS);
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });
    }

    /**
     * Creates a {@link UserStats} for the total stats for a {@link User}.
     *
     * @param userStats the {@link UserStats} to be created
     * @return the created {@link UserStats}
     */
    UserStats createTotalStats(final UserStats userStats) {
        SQL_LOGGER.debug("Inserting total stats for user ID {} to DB", userStats.userId());

        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .insertInto(USER_TOTAL_STATS)
                .columns(USER_TOTAL_STATS.USER_ID, USER_TOTAL_STATS.UTC_TIMESTAMP, USER_TOTAL_STATS.TOTAL_POINTS, USER_TOTAL_STATS.TOTAL_UNITS)
                .values(userStats.userId(), DateTimeConverterUtils.toUtcLocalDateTime(userStats.timestamp()), userStats.points(),
                userStats.units());
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });

        // The DB makes no change to this object, so we simply return the provided one
        return userStats;
    }

    /**
     * Retrieves the {@link UserStats} for a {@link User} with the provided ID.
     *
     * @param userId the ID of the {@link User} to whose {@link UserStats} are to be retrieved
     * @return an {@link Optional} of the retrieved {@link UserStats}
     */
    Optional<UserStats> getTotalStats(final int userId) {
        SQL_LOGGER.debug("Getting total stats for user ID: {}", userId);

        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select()
                .from(USER_TOTAL_STATS)
                .where(USER_TOTAL_STATS.USER_ID.equal(userId))
                .orderBy(USER_TOTAL_STATS.UTC_TIMESTAMP.desc())
                .limit(SINGLE_RESULT);
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(USER_TOTAL_STATS)
                .stream()
                .map(RecordConverter::toUserStats)
                .findAny();
        });
    }

    /**
     * Creates an {@link OffsetTcStats}, defining the offset points/units for the provided {@link User}.
     *
     * <p>
     * If an {@link OffsetTcStats} already exists for the {@link User}, the existing values are updated to be the addition of both
     * {@link OffsetTcStats}.
     *
     * @param userId        the ID of the {@link User} for whom the {@link OffsetTcStats} are being created
     * @param offsetTcStats the {@link OffsetTcStats} to be created
     * @return the created/updated {@link OffsetTcStats}, or {@link OffsetTcStats#empty()}
     */
    OffsetTcStats createOrUpdateOffsetStats(final int userId, final OffsetTcStats offsetTcStats) {
        SQL_LOGGER.debug("Adding/updating offset stats for user {}", userId);

        return executeQuery(dataSource, queryContext -> {
            final LocalDateTime currentUtcLocalDateTime = dateTimeUtils.currentUtcLocalDateTime();

            final var query = queryContext
                .insertInto(USER_OFFSET_TC_STATS)
                .columns(
                USER_OFFSET_TC_STATS.USER_ID,
                USER_OFFSET_TC_STATS.UTC_TIMESTAMP,
                USER_OFFSET_TC_STATS.OFFSET_POINTS,
                USER_OFFSET_TC_STATS.OFFSET_MULTIPLIED_POINTS,
                USER_OFFSET_TC_STATS.OFFSET_UNITS
            )
                .values(
                userId, currentUtcLocalDateTime,
                offsetTcStats.pointsOffset(),
                offsetTcStats.multipliedPointsOffset(),
                offsetTcStats.unitsOffset()
            )
                .onConflict(USER_OFFSET_TC_STATS.USER_ID)
                .doUpdate()
                .set(USER_OFFSET_TC_STATS.UTC_TIMESTAMP, currentUtcLocalDateTime)
                .set(USER_OFFSET_TC_STATS.OFFSET_POINTS, USER_OFFSET_TC_STATS.OFFSET_POINTS.plus(offsetTcStats.pointsOffset()))
                .set(USER_OFFSET_TC_STATS.OFFSET_MULTIPLIED_POINTS,
                USER_OFFSET_TC_STATS.OFFSET_MULTIPLIED_POINTS.plus(offsetTcStats.multipliedPointsOffset()))
                .set(USER_OFFSET_TC_STATS.OFFSET_UNITS, USER_OFFSET_TC_STATS.OFFSET_UNITS.plus(offsetTcStats.unitsOffset()))
                .returning();
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(USER_OFFSET_TC_STATS)
                .stream()
                .map(RecordConverter::toOffsetStats)
                .findAny()
                .orElse(OffsetTcStats.empty());
        });
    }

    /**
     * Retrieves the {@link OffsetTcStats} for a {@link User} with the provided ID.
     *
     * @param userId the ID of the {@link User} to whose {@link OffsetTcStats} are to be retrieved
     * @return an {@link Optional} of the retrieved {@link OffsetTcStats}
     */
    Optional<OffsetTcStats> getOffsetStats(final int userId) {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select(USER_OFFSET_TC_STATS.OFFSET_POINTS, USER_OFFSET_TC_STATS.OFFSET_MULTIPLIED_POINTS, USER_OFFSET_TC_STATS.OFFSET_UNITS)
                .from(USER_OFFSET_TC_STATS)
                .where(USER_OFFSET_TC_STATS.USER_ID.equal(userId))
                .orderBy(USER_OFFSET_TC_STATS.UTC_TIMESTAMP.desc())
                .limit(SINGLE_RESULT);
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(USER_OFFSET_TC_STATS)
                .stream()
                .map(RecordConverter::toOffsetStats)
                .findAny();
        });
    }

    /**
     * Deletes the {@link OffsetTcStats} for a {@link User} with the provided ID.
     *
     * @param userId the ID of the {@link User} to whose {@link OffsetTcStats} are to be deleted
     */
    void deleteOffsetStats(final int userId) {
        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .deleteFrom(USER_OFFSET_TC_STATS)
                .where(USER_OFFSET_TC_STATS.USER_ID.equal(userId));
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });
    }

    /**
     * Deletes the {@link OffsetTcStats} in the DB.
     */
    void deleteAllOffsetStats() {
        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .deleteFrom(USER_OFFSET_TC_STATS);
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });
    }

    /**
     * Creates a {@link RetiredUserTcStats}.
     *
     * @param retiredUserTcStats the {@link RetiredUserTcStats} for the deleted {@link User}
     * @return the {@link RetiredUserTcStats}
     */
    RetiredUserTcStats createRetiredUserStats(final RetiredUserTcStats retiredUserTcStats) {
        return executeQuery(dataSource, queryContext -> {
            final LocalDateTime currentUtcLocalDateTime = dateTimeUtils.currentUtcLocalDateTime();

            final var query = queryContext
                .insertInto(RETIRED_USER_STATS)
                .columns(
                RETIRED_USER_STATS.TEAM_ID,
                RETIRED_USER_STATS.USER_ID,
                RETIRED_USER_STATS.DISPLAY_USERNAME,
                RETIRED_USER_STATS.UTC_TIMESTAMP,
                RETIRED_USER_STATS.FINAL_POINTS,
                RETIRED_USER_STATS.FINAL_MULTIPLIED_POINTS,
                RETIRED_USER_STATS.FINAL_UNITS
            )
                .values(
                retiredUserTcStats.teamId(),
                retiredUserTcStats.userId(),
                retiredUserTcStats.displayName(),
                currentUtcLocalDateTime,
                retiredUserTcStats.points(),
                retiredUserTcStats.multipliedPoints(),
                retiredUserTcStats.units()
            )
                .returning();
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            final int retiredUserId = query
                .fetch()
                .getFirst()
                .getRetiredUserId();
            return RetiredUserTcStats.updateWithId(retiredUserId, retiredUserTcStats);
        });
    }

    /**
     * Retrieves all {@link RetiredUserTcStats} from the DB.
     *
     * @return a {@link Collection} of the retrieved {@link RetiredUserTcStats}
     */
    Collection<RetiredUserTcStats> getAllRetiredUserStats() {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select()
                .from(RETIRED_USER_STATS)
                .orderBy(RETIRED_USER_STATS.RETIRED_USER_ID.asc());
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(RETIRED_USER_STATS)
                .stream()
                .map(RecordConverter::toRetiredUserStats)
                .toList();
        });
    }

    /**
     * Deletes all {@link RetiredUserTcStats} in the DB.
     */
    void deleteAllRetiredUserStats() {
        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .deleteFrom(RETIRED_USER_STATS);
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });
    }
}
