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

import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Function;
import javax.sql.DataSource;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.exception.DataAccessException;
import org.jooq.impl.DSL;

/**
 * Utility class that executes the queries of {@link PostgresDbManager}.
 */
final class QueryExecutor {

    private QueryExecutor() {

    }

    /**
     * Executes a query with its own {@link Connection}, which is closed afterwards.
     *
     * @param dataSource the {@link DataSource} to query
     * @param sqlQuery   the query to execute
     * @param <T>        the type of the result
     * @return the result of the query
     * @throws DatabaseConnectionException thrown if the query cannot be executed, such as when it violates a constraint
     */
    static <T> T executeQuery(final DataSource dataSource, final Function<? super DSLContext, T> sqlQuery) {
        try (final Connection connection = dataSource.getConnection()) {
            final DSLContext queryContext = DSL.using(connection, SQLDialect.POSTGRES);
            return sqlQuery.apply(queryContext);
        } catch (final DataAccessException e) {
            throw new DatabaseConnectionException("Error executing query", e);
        } catch (final SQLException e) {
            throw new DatabaseConnectionException("Error closing DB connection", e);
        }
    }
}
