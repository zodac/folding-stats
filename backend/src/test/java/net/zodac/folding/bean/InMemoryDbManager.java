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

package net.zodac.folding.bean;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.zodac.folding.api.db.DbManager;
import net.zodac.folding.competition.RetiredUserTcStats;
import net.zodac.folding.foldingathome.UserStats;
import net.zodac.folding.hardware.Hardware;
import net.zodac.folding.team.Team;
import net.zodac.folding.user.User;
import net.zodac.folding.user.change.UserChange;

/**
 * A {@link DbManager} for tests, which keeps everything in memory. A {@link Method} that is not supported throws an {@link Exception}.
 */
public final class InMemoryDbManager implements InvocationHandler {

    private final Map<String, Map<Integer, Object>> tables = new HashMap<>();
    private int nextId = 1;

    private InMemoryDbManager() {

    }

    /**
     * Creates an empty {@link DbManager}.
     *
     * @return the created {@link DbManager}
     */
    public static DbManager create() {
        return (DbManager) Proxy.newProxyInstance(Thread.currentThread().getContextClassLoader(), new Class<?>[] {DbManager.class},
            new InMemoryDbManager());
    }

    @Override
    public Object invoke(final Object proxy, final Method method, final Object... args) {
        return switch (method.getName()) {
            case "createHardware" -> put("hardware", nextId, Hardware.updateWithId(nextId, (Hardware) args[0]));
            case "updateHardware" -> put("hardware", ((Hardware) args[0]).id(), args[0]);
            case "getHardware" -> get("hardware", args[0]);
            case "getAllTeams" -> List.<Team>of();
            case "createUser" -> put("users", nextId, User.updateWithId(nextId, (User) args[0]));
            case "updateUser" -> put("users", ((User) args[0]).id(), args[0]);
            case "getUser" -> get("users", args[0]);
            case "getAllUsers" -> getAll("users");
            case "createUserChange" -> put("changes", nextId, UserChange.updateWithId(nextId, (UserChange) args[0]));
            case "updateUserChange" -> put("changes", ((UserChange) args[0]).id(), args[0]);
            case "createInitialStats" -> put("initial", ((UserStats) args[0]).userId(), args[0]);
            case "getInitialStats" -> get("initial", args[0]);
            case "deleteInitialStats" -> remove("initial", args[0]);
            case "deleteAllInitialStats" -> clear("initial");
            case "createTotalStats" -> put("total", ((UserStats) args[0]).userId(), args[0]);
            case "getTotalStats" -> get("total", args[0]);
            case "createHourlyTcStats" -> put("hourly", ((UserStats) args[0]).userId(), args[0]);
            case "getHourlyTcStats" -> get("hourly", args[0]);
            case "createOrUpdateOffsetStats" -> put("offset", (Integer) args[0], args[1]);
            case "getOffsetStats" -> get("offset", args[0]);
            case "deleteOffsetStats" -> remove("offset", args[0]);
            case "deleteAllOffsetStats" -> clear("offset");
            case "createRetiredUserStats" -> put("retired", nextId, RetiredUserTcStats.updateWithId(nextId, (RetiredUserTcStats) args[0]));
            case "getAllRetiredUserStats" -> getAll("retired");
            case "deleteAllRetiredUserStats" -> clear("retired");
            default -> throw new UnsupportedOperationException(method.getName());
        };
    }

    private Object put(final String table, final int id, final Object value) {
        table(table).put(id, value);
        nextId++;
        return value;
    }

    private Optional<Object> get(final String table, final Object id) {
        return Optional.ofNullable(table(table).get((Integer) id));
    }

    private List<Object> getAll(final String table) {
        return List.copyOf(table(table).values());
    }

    private Object remove(final String table, final Object id) {
        table(table).remove((Integer) id);
        return table;
    }

    private Object clear(final String table) {
        table(table).clear();
        return table;
    }

    private Map<Integer, Object> table(final String table) {
        return tables.computeIfAbsent(table, _ -> new HashMap<>());
    }
}
