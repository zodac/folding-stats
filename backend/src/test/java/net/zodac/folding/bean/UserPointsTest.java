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
import static org.assertj.core.api.Assertions.tuple;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.zodac.folding.api.exception.ExternalConnectionException;
import net.zodac.folding.api.state.ParsingState;
import net.zodac.folding.api.state.SystemState;
import net.zodac.folding.api.stats.FoldingStatsDetails;
import net.zodac.folding.api.stats.FoldingStatsRetriever;
import net.zodac.folding.api.tc.Category;
import net.zodac.folding.api.tc.Role;
import net.zodac.folding.api.tc.Team;
import net.zodac.folding.api.tc.User;
import net.zodac.folding.api.tc.change.UserChange;
import net.zodac.folding.api.tc.change.UserChangeState;
import net.zodac.folding.api.tc.stats.OffsetTcStats;
import net.zodac.folding.api.tc.stats.RetiredUserTcStats;
import net.zodac.folding.api.tc.stats.Stats;
import net.zodac.folding.api.tc.stats.UserStats;
import net.zodac.folding.bean.tc.LeaderboardStatsGenerator;
import net.zodac.folding.bean.tc.scheduled.TeamCompetitionScheduler;
import net.zodac.folding.bean.tc.user.UserChangeApplier;
import net.zodac.folding.bean.tc.user.UserStatsParser;
import net.zodac.folding.bean.tc.user.UserStatsResetter;
import net.zodac.folding.bean.tc.user.UserStatsStorer;
import net.zodac.folding.bean.tc.user.UserTcStatsCalculator;
import net.zodac.folding.hardware.Hardware;
import net.zodac.folding.hardware.HardwareMake;
import net.zodac.folding.hardware.HardwareType;
import net.zodac.folding.hardware.ppd.LarsHardwareUpdater;
import net.zodac.folding.hardware.ppd.PpdData;
import net.zodac.folding.hardware.ppd.PpdHardwareUpdater;
import net.zodac.folding.state.ParsingStateManager;
import net.zodac.folding.state.SystemStateManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the points of a {@link User} during a {@code Team Competition}, whatever happens to them.
 */
class UserPointsTest {

    private static final String PASSKEY = "a".repeat(32);
    private static final String OTHER_PASSKEY = "b".repeat(32);
    private static final Team TEAM = Team.create(1, "team", null, null);
    private static final Team OTHER_TEAM = Team.create(2, "otherTeam", null, null);

    private final FakeFoldingAtHome foldingAtHome = new FakeFoldingAtHome();
    private StatsRepository statsRepository;
    private UserStatsParser userStatsParser;
    private FoldingRepositoryImpl foldingRepository;
    private UserStatsResetter userStatsResetter;
    private Storage storage;
    private Hardware hardware;

    @BeforeEach
    void setUp() {
        ParsingStateManager.next(ParsingState.ENABLED_TEAM_COMPETITION);
        storage = new Storage(InMemoryDbManager.create());
        statsRepository = new StatsRepository(storage);
        userStatsParser = new UserStatsParser(foldingAtHome, statsRepository, new UserTcStatsCalculator(statsRepository));
        foldingRepository = new FoldingRepositoryImpl(foldingAtHome, statsRepository, storage, userStatsParser);
        userStatsResetter = new UserStatsResetter(foldingRepository, statsRepository, userStatsParser);
        hardware = foldingRepository.createHardware(hardware(0, 1.00d));
    }

    @Test
    void whenCaptainIsReplaced_thenOldCaptainKeepsPasskey() {
        final User oldCaptain = createUser(PASSKEY, Role.CAPTAIN);
        final User newCaptain = createUser(OTHER_PASSKEY, Role.CAPTAIN);

        final User updatedCaptain = foldingRepository.getUserWithPasskey(oldCaptain.id());
        assertThat(updatedCaptain.passkey())
            .isEqualTo(PASSKEY);
        assertThat(updatedCaptain.role())
            .isEqualTo(Role.MEMBER);
        assertThat(foldingRepository.getUserWithPasskey(newCaptain.id()).role())
            .isEqualTo(Role.CAPTAIN);
    }

    @Test
    void whenMonthStarts_thenPointsSinceEndOfPreviousMonthAreNotCounted() {
        foldingAtHome.setPoints(PASSKEY, 1_000L);
        final User user = createUser(PASSKEY, Role.MEMBER);
        foldingAtHome.setPoints(PASSKEY, 1_100L);
        assertThat(updateAndGetPoints(user))
            .isEqualTo(100L);

        userStatsResetter.resetTeamCompetitionStatsForEndOfMonth();
        assertThat(statsRepository.getHourlyTcStats(user).points())
            .isZero();

        foldingAtHome.setPoints(PASSKEY, 1_500L);
        scheduler().startOfTeamCompetition();
        assertThat(statsRepository.getInitialStats(user).points())
            .isEqualTo(1_500L);
        assertThat(SystemStateManager.current())
            .isEqualTo(SystemState.WRITE_EXECUTED);

        foldingAtHome.setPoints(PASSKEY, 1_520L);
        assertThat(updateAndGetPoints(user))
            .isEqualTo(20L);
    }

    @Test
    void whenMonthEnds_thenOffsetsAndRetiredUsersAreRemoved() {
        final User user = createUser(PASSKEY, Role.MEMBER);
        foldingAtHome.setPoints(PASSKEY, 100L);
        updateAndGetPoints(user);
        final User movedUser = foldingRepository.updateUser(User.updateTeam(user, OTHER_TEAM), user);
        statsRepository.createOrUpdateOffsetStats(movedUser, OffsetTcStats.create(300L, 300L, 3));

        userStatsResetter.resetTeamCompetitionStatsForEndOfMonth();

        assertThat(storage.getAllRetiredUsers())
            .isEmpty();
        assertThat(updateAndGetPoints(movedUser))
            .isZero();
    }

    @Test
    void whenMonthStarts_givenFoldingAtHomeIsUnavailable_thenNextUpdateSetsInitialStats() {
        final User user = createUser(PASSKEY, Role.MEMBER);
        foldingAtHome.setPoints(PASSKEY, 1_000L);
        assertThat(updateAndGetPoints(user))
            .isEqualTo(1_000L);

        foldingAtHome.setAvailable(false);
        userStatsResetter.resetTeamCompetitionStatsForStartOfMonth();
        foldingAtHome.setAvailable(true);

        assertThat(updateAndGetPoints(user))
            .isZero();
    }

    @Test
    void whenUserIsCreated_givenFoldingAtHomeIsUnavailable_thenUserEarnsPointsFromNextUpdate() {
        foldingAtHome.setAvailable(false);
        final User user = createUser(PASSKEY, Role.MEMBER);
        foldingAtHome.setAvailable(true);

        foldingAtHome.setPoints(PASSKEY, 500L);
        assertThat(updateAndGetPoints(user))
            .isZero();

        foldingAtHome.setPoints(PASSKEY, 600L);
        assertThat(updateAndGetPoints(user))
            .isEqualTo(100L);
    }

    @Test
    void whenMultiplierChanges_thenEarnedPointsKeepOldMultiplier() {
        final User user = createUser(PASSKEY, Role.MEMBER);
        foldingAtHome.setPoints(PASSKEY, 100L);
        assertThat(updateAndGetPoints(user))
            .isEqualTo(100L);

        foldingRepository.updateHardware(hardware(hardware.id(), 2.00d), hardware);
        foldingAtHome.setPoints(PASSKEY, 110L);
        assertThat(updateAndGetPoints(user))
            .isEqualTo(120L);
    }

    @Test
    void whenMultiplierChanges_givenFoldingAtHomeIsUnavailable_thenEarnedPointsKeepOldMultiplier() {
        final User user = createUser(PASSKEY, Role.MEMBER);
        foldingAtHome.setPoints(PASSKEY, 100L);
        assertThat(updateAndGetPoints(user))
            .isEqualTo(100L);

        foldingAtHome.setAvailable(false);
        foldingRepository.updateHardware(hardware(hardware.id(), 2.00d), hardware);
        foldingAtHome.setAvailable(true);

        assertThat(updateAndGetPoints(user))
            .isEqualTo(100L);
        foldingAtHome.setPoints(PASSKEY, 110L);
        assertThat(updateAndGetPoints(user))
            .isEqualTo(120L);
    }

    @Test
    void whenPasskeyChanges_thenLifetimePointsOfNewPasskeyAreNotCounted() {
        final User user = createUser(PASSKEY, Role.MEMBER);
        foldingAtHome.setPoints(PASSKEY, 100L);
        foldingAtHome.setPoints(OTHER_PASSKEY, 1_000_000L);
        updateAndGetPoints(user);

        foldingRepository.updateUser(withValues(user, user.foldingUserName(), OTHER_PASSKEY, hardware), user);
        assertThat(updateAndGetPoints(user))
            .isEqualTo(100L);
        foldingAtHome.setPoints(OTHER_PASSKEY, 1_000_010L);
        assertThat(updateAndGetPoints(user))
            .isEqualTo(110L);
    }

    @Test
    void whenHardwareChanges_thenEarnedPointsKeepOldMultiplier() {
        final User user = createUser(PASSKEY, Role.MEMBER);
        foldingAtHome.setPoints(PASSKEY, 100L);
        updateAndGetPoints(user);

        final Hardware newHardware = foldingRepository.createHardware(hardware(0, 2.00d));
        foldingRepository.updateUser(withValues(user, user.foldingUserName(), PASSKEY, newHardware), user);
        foldingAtHome.setPoints(PASSKEY, 110L);
        assertThat(updateAndGetPoints(user))
            .isEqualTo(120L);
    }

    @Test
    void whenFoldingUserNameChanges_thenInitialStatsAreUpdated() {
        final User user = createUser(PASSKEY, Role.MEMBER);
        foldingAtHome.setPoints(PASSKEY, 100L);

        foldingRepository.updateUser(withValues(user, "newName", PASSKEY, hardware), user);
        assertThat(statsRepository.getInitialStats(user).points())
            .isEqualTo(100L);
    }

    @Test
    void whenUserIsUpdated_givenNothingAffectsStats_thenInitialStatsAreNotChanged() {
        final User user = createUser(PASSKEY, Role.MEMBER);
        foldingAtHome.setPoints(PASSKEY, 100L);

        foldingRepository.updateUser(User.create(user.id(), user.foldingUserName(), "newDisplayName", user.passkey(), user.category(), null, null,
            user.hardware(), user.team(), user.role()), user);
        assertThat(statsRepository.getInitialStats(user).points())
            .isZero();
        assertThat(updateAndGetPoints(user))
            .isEqualTo(100L);
    }

    @Test
    void whenTeamChanges_givenOffset_thenPointsAreOnlyCountedForOldTeam() {
        final User user = createUser(PASSKEY, Role.MEMBER);
        statsRepository.createOrUpdateOffsetStats(user, OffsetTcStats.create(300L, 300L, 3));
        foldingAtHome.setPoints(PASSKEY, 100L);
        assertThat(updateAndGetPoints(user))
            .isEqualTo(400L);

        final User movedUser = foldingRepository.updateUser(User.updateTeam(user, OTHER_TEAM), user);
        assertThat(updateAndGetPoints(movedUser))
            .isZero();
        foldingAtHome.setPoints(PASSKEY, 150L);
        assertThat(updateAndGetPoints(movedUser))
            .isEqualTo(50L);

        foldingRepository.updateUser(User.updateTeam(movedUser, TEAM), movedUser);
        assertThat(storage.getAllRetiredUsers())
            .extracting(RetiredUserTcStats::teamId, RetiredUserTcStats::multipliedPoints)
            .containsExactlyInAnyOrder(tuple(TEAM.id(), 400L), tuple(OTHER_TEAM.id(), 50L));
    }

    @Test
    void whenTeamChanges_givenUserWithoutAnyStats_thenNextUpdateSetsInitialStats() {
        foldingAtHome.setAvailable(false);
        final User user = createUser(PASSKEY, Role.MEMBER);
        final User movedUser = foldingRepository.updateUser(User.updateTeam(user, OTHER_TEAM), user);
        foldingAtHome.setAvailable(true);

        foldingAtHome.setPoints(PASSKEY, 500L);
        assertThat(updateAndGetPoints(movedUser))
            .isZero();
        assertThat(storage.getAllRetiredUsers())
            .isEmpty();
    }

    @Test
    void whenChangeIsApplied_givenUserWasUpdatedSinceRequest_thenOnlyRequestedValuesAreChanged() {
        final User user = createUser(PASSKEY, Role.MEMBER);
        final User requestedUser = User.create(user.id(), "newName", user.displayName(), user.passkey(), user.category(), null,
            "https://www.example.com", user.hardware(), user.team(), user.role());
        final UserChange userChange =
            foldingRepository.createUserChange(UserChange.createNow(user, requestedUser, UserChangeState.APPROVED_NEXT_MONTH));

        final Hardware updatedHardware = foldingRepository.updateHardware(hardware(hardware.id(), 5.00d), hardware);
        final User currentUser = foldingRepository.getUserWithPasskey(user.id());
        final User movedUser = User.create(user.id(), user.foldingUserName(), "newDisplayName", OTHER_PASSKEY, user.category(),
            "https://www.example.com/profile", null, updatedHardware, OTHER_TEAM, Role.CAPTAIN);
        foldingRepository.updateUser(movedUser, currentUser);
        SystemStateManager.next(SystemState.AVAILABLE);

        final UserChange appliedChange = new UserChangeApplier(foldingRepository).apply(userChange);

        assertThat(appliedChange.state())
            .isEqualTo(UserChangeState.COMPLETED);
        assertThat(SystemStateManager.current())
            .isEqualTo(SystemState.WRITE_EXECUTED);

        final User expectedUser = User.create(user.id(), "newName", "newDisplayName", OTHER_PASSKEY, user.category(),
            "https://www.example.com/profile", "https://www.example.com", updatedHardware, OTHER_TEAM, Role.CAPTAIN);
        assertThat(foldingRepository.getUserWithPasskey(user.id()))
            .isEqualTo(expectedUser);
    }

    @Test
    void whenChangeIsApplied_givenNewPasskeyAndHardware_thenBothAreChanged_andCurrentHardwareIsUsed() {
        final User user = createUser(PASSKEY, Role.MEMBER);
        final Hardware newHardware = foldingRepository.createHardware(hardware(0, 3.00d));
        final User requestedUser = User.create(user.id(), user.foldingUserName(), user.displayName(), OTHER_PASSKEY, user.category(), null, null,
            newHardware, user.team(), user.role());
        final UserChange userChange =
            foldingRepository.createUserChange(UserChange.createNow(user, requestedUser, UserChangeState.APPROVED_NEXT_MONTH));
        final Hardware updatedHardware = foldingRepository.updateHardware(hardware(newHardware.id(), 4.00d), newHardware);

        new UserChangeApplier(foldingRepository).apply(userChange);

        final User updatedUser = foldingRepository.getUserWithPasskey(user.id());
        assertThat(updatedUser.passkey())
            .isEqualTo(OTHER_PASSKEY);
        assertThat(updatedUser.hardware())
            .isEqualTo(updatedHardware);
    }

    @Test
    void whenSummaryIsRetrieved_givenStatsAreBeingUpdated_thenWritesRemainBlocked() {
        SystemStateManager.next(SystemState.UPDATING_STATS);
        statsRepository.getAllTeamsSummary();
        assertThat(SystemStateManager.current())
            .isEqualTo(SystemState.UPDATING_STATS);

        SystemStateManager.next(SystemState.WRITE_EXECUTED);
        statsRepository.getAllTeamsSummary();
        assertThat(SystemStateManager.current())
            .isEqualTo(SystemState.AVAILABLE);
    }

    private long updateAndGetPoints(final User user) {
        userStatsParser.parseTcStatsForUsers(foldingRepository.getAllUsersWithPasskeys());
        return statsRepository.getHourlyTcStats(user).multipliedPoints();
    }

    private TeamCompetitionScheduler scheduler() {
        return new TeamCompetitionScheduler(
            new LarsHardwareUpdater(_ -> PpdData.createPartial("test", List.of()), new PpdHardwareUpdater(foldingRepository)),
            new UserChangeApplier(foldingRepository),
            userStatsResetter,
            new UserStatsStorer(new LeaderboardStatsGenerator(statsRepository), statsRepository)
        );
    }

    private static User withValues(final User user, final String foldingUserName, final String passkey, final Hardware hardware) {
        return User.create(user.id(), foldingUserName, user.displayName(), passkey, user.category(), null, null, hardware, user.team(), user.role());
    }

    private User createUser(final String passkey, final Role role) {
        return foldingRepository.createUser(User.create(User.EMPTY_USER_ID, "user", "C++ 100%", passkey, Category.NVIDIA_GPU, null, null, hardware,
            TEAM, role));
    }

    private static Hardware hardware(final int id, final double multiplier) {
        return Hardware.create(id, "hardware", "hardware", HardwareMake.NVIDIA, HardwareType.GPU, multiplier, 1L);
    }

    private static final class FakeFoldingAtHome implements FoldingStatsRetriever {

        private final Map<String, Long> pointsByPasskey = new HashMap<>();
        private boolean available = true;

        void setPoints(final String passkey, final long points) {
            pointsByPasskey.put(passkey, points);
        }

        void setAvailable(final boolean isAvailable) {
            available = isAvailable;
        }

        @Override
        public Stats getStats(final FoldingStatsDetails foldingStatsDetails) throws ExternalConnectionException {
            if (!available) {
                throw new ExternalConnectionException("https://www.example.com", "Unavailable");
            }
            return Stats.create(pointsByPasskey.getOrDefault(foldingStatsDetails.passkey(), 0L), 1);
        }

        @Override
        public UserStats getTotalStats(final User user) throws ExternalConnectionException {
            final Stats stats = getStats(FoldingStatsDetails.createFromUser(user));
            return UserStats.createNow(user.id(), stats.points(), stats.units());
        }
    }
}
