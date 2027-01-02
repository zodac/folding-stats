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
import static net.zodac.folding.db.postgres.gen.tables.MonthlyResults.MONTHLY_RESULTS;
import static org.jooq.impl.DSL.month;
import static org.jooq.impl.DSL.year;

import java.time.Month;
import java.time.Year;
import java.util.Optional;
import javax.sql.DataSource;
import net.zodac.folding.api.tc.result.MonthlyResult;
import net.zodac.folding.api.util.LoggerName;
import net.zodac.folding.rest.api.util.RestUtilConstants;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The queries of {@link PostgresDbManager} for {@link MonthlyResult}s.
 *
 * @param dataSource the {@link DataSource} to query
 */
record MonthlyResultQueries(DataSource dataSource) {

    private static final Logger SQL_LOGGER = LogManager.getLogger(LoggerName.SQL.get());
    private static final int SINGLE_RESULT = 1;

    /**
     * Creates a {@link MonthlyResult}.
     *
     * @param monthlyResult the {@link MonthlyResult} to be created
     * @return the created {@link MonthlyResult}
     */
    MonthlyResult createMonthlyResult(final MonthlyResult monthlyResult) {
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

    /**
     * Retrieves the latest {@link MonthlyResult} of a {@link Month}/{@link Year}.
     *
     * @param month the {@link Month} of the {@link MonthlyResult}
     * @param year  the {@link Year} of the {@link MonthlyResult}
     * @return an {@link Optional} of the {@link MonthlyResult}
     */
    Optional<MonthlyResult> getMonthlyResult(final Month month, final Year year) {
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
}
