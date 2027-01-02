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
import static net.zodac.folding.db.postgres.gen.tables.UserChanges.USER_CHANGES;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;
import net.zodac.folding.api.tc.change.UserChange;
import net.zodac.folding.api.tc.change.UserChangeState;
import net.zodac.folding.api.util.DateTimeUtils;
import net.zodac.folding.api.util.LoggerName;
import net.zodac.folding.rest.api.util.RestUtilConstants;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The queries of {@link PostgresDbManager} for the {@link UserChange}s.
 *
 * @param dataSource    the {@link DataSource} to query
 * @param dateTimeUtils the {@link DateTimeUtils} to retrieve the current time
 */
record UserChangeQueries(DataSource dataSource, DateTimeUtils dateTimeUtils) {

    private static final Logger SQL_LOGGER = LogManager.getLogger(LoggerName.SQL.get());

    /**
     * Creates a {@link UserChange} instance in the DB.
     *
     * @param userChange the {@link UserChange} to persist
     * @return the {@link UserChange} updated with an ID
     */
    UserChange createUserChange(final UserChange userChange) {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .insertInto(USER_CHANGES)
                .columns(
                USER_CHANGES.CREATED_UTC_TIMESTAMP,
                USER_CHANGES.UPDATED_UTC_TIMESTAMP,
                USER_CHANGES.USER_ID,
                USER_CHANGES.PREVIOUS_USER,
                USER_CHANGES.NEW_USER,
                USER_CHANGES.STATE
            )
                .values(
                userChange.createdUtcTimestamp(),
                userChange.updatedUtcTimestamp(),
                userChange.previousUser().id(),
                RestUtilConstants.JSON_MAPPER.writeValueAsString(userChange.previousUser()),
                RestUtilConstants.JSON_MAPPER.writeValueAsString(userChange.newUser()),
                userChange.state().toString()
            )
                .returning(USER_CHANGES.USER_CHANGE_ID);
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            final int userChangeId = query
                .fetch()
                .getFirst()
                .getUserChangeId();
            return UserChange.updateWithId(userChangeId, userChange);
        });
    }

    /**
     * Retrieves any {@link UserChange}s that contain one of the provided {@code states} from the DB.
     *
     * @param states         the {@link UserChangeState}s to look for
     * @param numberOfMonths the number of months back from which to retrieve {@link UserChange}s (<b>0</b> means retrieve all)
     * @return all {@link UserChange}s with any of the provided {@link UserChangeState}s
     */
    Collection<UserChange> getAllUserChanges(final Collection<UserChangeState> states, final long numberOfMonths) {
        return numberOfMonths == 0L
            ? getAllUserChangesWithState(states)
            : getAllUserChangesWithStateForPastMonths(states, numberOfMonths);
    }

    private List<UserChange> getAllUserChangesWithState(final Collection<UserChangeState> states) {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select()
                .from(USER_CHANGES)
                .where(USER_CHANGES.STATE.in(states))
                .orderBy(USER_CHANGES.USER_CHANGE_ID.asc());
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(USER_CHANGES)
                .stream()
                .map(RecordConverter::toUserChange)
                .toList();
        });
    }

    private List<UserChange> getAllUserChangesWithStateForPastMonths(final Collection<UserChangeState> states, final long numberOfMonths) {
        final LocalDateTime toTime = dateTimeUtils.currentUtcLocalDateTime();
        final LocalDateTime fromTime = toTime.minusMonths(numberOfMonths);

        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select()
                .from(USER_CHANGES)
                .where(USER_CHANGES.STATE.in(states))
                .and(USER_CHANGES.UPDATED_UTC_TIMESTAMP.between(fromTime).and(toTime))
                .orderBy(USER_CHANGES.USER_CHANGE_ID.asc());
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(USER_CHANGES)
                .stream()
                .map(RecordConverter::toUserChange)
                .toList();
        });
    }

    /**
     * Retrieves a {@link UserChange} with the given ID from the DB.
     *
     * @param userChangeId the ID of the {@link UserChange} to retrieve
     * @return an {@link Optional} of the retrieved {@link UserChange}
     */
    Optional<UserChange> getUserChange(final int userChangeId) {
        return executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .select()
                .from(USER_CHANGES)
                .where(USER_CHANGES.USER_CHANGE_ID.equal(userChangeId));
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query
                .fetch()
                .into(USER_CHANGES)
                .stream()
                .map(RecordConverter::toUserChange)
                .findAny();
        });
    }

    /**
     * Updates an existing {@link UserChange} in the system, matching on ID.
     *
     * @param userChangeToUpdate the {@link UserChange} with updated values
     * @return the updated {@link UserChange}
     */
    UserChange updateUserChange(final UserChange userChangeToUpdate) {
        executeQuery(dataSource, queryContext -> {
            final var query = queryContext
                .update(USER_CHANGES)
                .set(USER_CHANGES.CREATED_UTC_TIMESTAMP, userChangeToUpdate.createdUtcTimestamp())
                .set(USER_CHANGES.UPDATED_UTC_TIMESTAMP, userChangeToUpdate.updatedUtcTimestamp())
                .set(USER_CHANGES.PREVIOUS_USER, RestUtilConstants.JSON_MAPPER.writeValueAsString(userChangeToUpdate.previousUser()))
                .set(USER_CHANGES.NEW_USER, RestUtilConstants.JSON_MAPPER.writeValueAsString(userChangeToUpdate.newUser()))
                .set(USER_CHANGES.STATE, userChangeToUpdate.state().toString())
                .where(USER_CHANGES.USER_CHANGE_ID.equal(userChangeToUpdate.id()));
            SQL_LOGGER.debug("Executing SQL: '{}'", query);

            return query.execute();
        });

        // The DB makes no change to this object, so we simply return the provided one
        return userChangeToUpdate;
    }
}
