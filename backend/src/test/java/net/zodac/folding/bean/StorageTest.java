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

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.IntStream;
import net.zodac.folding.api.db.DbManager;
import net.zodac.folding.api.tc.Category;
import net.zodac.folding.api.tc.Role;
import net.zodac.folding.api.tc.Team;
import net.zodac.folding.api.tc.User;
import net.zodac.folding.api.tc.stats.RetiredUserTcStats;
import net.zodac.folding.api.tc.stats.UserTcStats;
import net.zodac.folding.hardware.Hardware;
import net.zodac.folding.hardware.HardwareMake;
import net.zodac.folding.hardware.HardwareType;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link Storage}.
 */
class StorageTest {

    private static final int LARGE_NUMBER_OF_ENTRIES = 500;
    private static final Hardware HARDWARE = Hardware.create(1, "hardware", "hardware", HardwareMake.NVIDIA, HardwareType.GPU, 1.00d, 1L);
    private static final Team TEAM = createTeam(1);

    @Test
    void whenGettingAllUsers_givenManyUsers_thenAllAreReturnedFromTheCache() {
        final Collection<User> users = IntStream.rangeClosed(1, LARGE_NUMBER_OF_ENTRIES).mapToObj(StorageTest::createUser).toList();
        final Storage storage = new Storage(createDbManager("getAllUsers", users));

        storage.getAllUsers();

        // Retrieved one at a time, as the cache may evict entries in the background
        for (int i = 0; i < LARGE_NUMBER_OF_ENTRIES; i++) {
            assertThat(storage.getAllUsers())
                .as("Expected every user to be returned")
                .containsExactlyInAnyOrderElementsOf(users);
        }
    }

    @Test
    void whenGettingAllTeams_givenManyTeams_thenAllAreReturnedFromTheCache() {
        final Collection<Team> teams = IntStream.rangeClosed(1, LARGE_NUMBER_OF_ENTRIES).mapToObj(StorageTest::createTeam).toList();
        final Storage storage = new Storage(createDbManager("getAllTeams", teams));

        storage.getAllTeams();

        for (int i = 0; i < LARGE_NUMBER_OF_ENTRIES; i++) {
            assertThat(storage.getAllTeams())
                .as("Expected every team to be returned")
                .containsExactlyInAnyOrderElementsOf(teams);
        }
    }

    @Test
    void whenGettingAllRetiredUsers_givenOneIsCreatedBeforeTheOthersAreCached_thenAllAreReturned() {
        final Collection<RetiredUserTcStats> inDb = new ArrayList<>(List.of(createRetiredUser(1), createRetiredUser(2)));
        final Storage storage = new Storage(createDbManager("getAllRetiredUserStats", inDb));

        final RetiredUserTcStats newRetiredUser = createRetiredUser(3);
        inDb.add(newRetiredUser);
        storage.createRetiredUserStats(newRetiredUser);

        assertThat(storage.getAllRetiredUsers())
            .as("Expected the retired users that were not yet cached to also be returned")
            .containsExactlyInAnyOrderElementsOf(inDb);
    }

    @Test
    void whenCreatingRetiredUser_givenOthersAreAlreadyCached_thenItIsReturned_andAddedToTheCache() {
        final RetiredUserTcStats existingRetiredUser = createRetiredUser(1);
        final Storage storage = new Storage(createDbManager("getAllRetiredUserStats", List.of(existingRetiredUser)));
        storage.getAllRetiredUsers();

        final RetiredUserTcStats newRetiredUser = createRetiredUser(2);
        assertThat(storage.createRetiredUserStats(newRetiredUser))
            .as("Expected the created retired user to be returned")
            .isEqualTo(newRetiredUser);

        assertThat(storage.getAllRetiredUsers())
            .as("Expected the created retired user to be cached with the others")
            .containsExactlyInAnyOrder(existingRetiredUser, newRetiredUser);
    }

    @Test
    void whenGettingAllRetiredUsers_givenAllAreDeleted_thenNoneAreReturned() {
        final Collection<RetiredUserTcStats> inDb = new ArrayList<>(List.of(createRetiredUser(1)));
        final Storage storage = new Storage(createDbManager("getAllRetiredUserStats", inDb));
        storage.getAllRetiredUsers();

        storage.deleteAllRetiredUserTcStats();

        assertThat(inDb)
            .as("Expected the retired users to be deleted from the database")
            .isEmpty();
        assertThat(storage.getAllRetiredUsers())
            .as("Expected no retired users")
            .isEmpty();
    }

    // Returns the given values for the 'getAll' method, clears them for any 'deleteAll' method, and otherwise returns the argument
    private static DbManager createDbManager(final String getAllMethodName, final Collection<?> values) {
        final ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        return (DbManager) Proxy.newProxyInstance(classLoader, new Class<?>[] {DbManager.class}, (_, method, args) -> {
            if (method.getName().equals(getAllMethodName)) {
                return List.copyOf(values);
            }
            if (method.getName().startsWith("deleteAll")) {
                values.clear();
                return null;
            }
            return args[0];
        });
    }

    private static Team createTeam(final int teamId) {
        return Team.create(teamId, "team" + teamId, null, null);
    }

    private static User createUser(final int userId) {
        return User.create(userId, "user" + userId, "user" + userId, "DummyPasskey12345678901234567890", Category.NVIDIA_GPU, null, null, HARDWARE,
            TEAM, Role.MEMBER);
    }

    private static RetiredUserTcStats createRetiredUser(final int retiredUserId) {
        return RetiredUserTcStats.create(retiredUserId, TEAM.id(), "user" + retiredUserId, UserTcStats.createNow(retiredUserId, 1L, 1L, 1));
    }
}
