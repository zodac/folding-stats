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

package net.zodac.folding.test.integration;

import static net.zodac.folding.api.util.EncodingUtils.encodeBasicAuthentication;
import static net.zodac.folding.rest.api.util.RestUtilConstants.HTTP_CLIENT;
import static net.zodac.folding.test.integration.util.DummyAuthenticationData.ADMIN_USER;
import static net.zodac.folding.test.integration.util.DummyDataGenerator.generateHardware;
import static net.zodac.folding.test.integration.util.DummyDataGenerator.generateHardwareWithMultiplier;
import static net.zodac.folding.test.integration.util.DummyDataGenerator.generateTeam;
import static net.zodac.folding.test.integration.util.DummyDataGenerator.generateUser;
import static net.zodac.folding.test.integration.util.DummyDataGenerator.generateUserWithHardwareId;
import static net.zodac.folding.test.integration.util.DummyDataGenerator.generateUserWithHardwareIdAndTeamId;
import static net.zodac.folding.test.integration.util.DummyDataGenerator.generateUserWithTeamId;
import static net.zodac.folding.test.integration.util.DummyDataGenerator.generateUserWithTeamIdAndCategory;
import static net.zodac.folding.test.integration.util.SystemCleaner.cleanSystemForComplexTests;
import static net.zodac.folding.test.integration.util.TestConstants.FOLDING_URL;
import static net.zodac.folding.test.integration.util.rest.request.HardwareUtils.HARDWARE_REQUEST_SENDER;
import static net.zodac.folding.test.integration.util.rest.request.TeamCompetitionStatsUtils.TEAM_COMPETITION_REQUEST_SENDER;
import static net.zodac.folding.test.integration.util.rest.request.TeamCompetitionStatsUtils.getActiveUserFromTeam;
import static net.zodac.folding.test.integration.util.rest.request.TeamCompetitionStatsUtils.getRetiredUserFromTeam;
import static net.zodac.folding.test.integration.util.rest.request.TeamCompetitionStatsUtils.getTeamFromCompetition;
import static net.zodac.folding.test.integration.util.rest.request.TeamCompetitionStatsUtils.manuallyUpdateStats;
import static net.zodac.folding.test.integration.util.rest.request.TeamCompetitionStatsUtils.offsetUserPoints;
import static net.zodac.folding.test.integration.util.rest.request.UserUtils.USER_REQUEST_SENDER;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Collection;
import net.zodac.folding.api.tc.Category;
import net.zodac.folding.api.tc.Hardware;
import net.zodac.folding.api.tc.Team;
import net.zodac.folding.api.tc.User;
import net.zodac.folding.api.tc.stats.OffsetTcStats;
import net.zodac.folding.client.java.response.TeamCompetitionStatsResponseParser;
import net.zodac.folding.rest.api.exception.FoldingRestException;
import net.zodac.folding.rest.api.header.ContentType;
import net.zodac.folding.rest.api.header.RestHeader;
import net.zodac.folding.rest.api.tc.AllTeamsSummary;
import net.zodac.folding.rest.api.tc.CompetitionSummary;
import net.zodac.folding.rest.api.tc.TeamSummary;
import net.zodac.folding.rest.api.tc.UserSummary;
import net.zodac.folding.rest.api.tc.request.HardwareRequest;
import net.zodac.folding.rest.api.tc.request.UserRequest;
import net.zodac.folding.rest.api.util.RestUtilConstants;
import net.zodac.folding.test.integration.util.TestConstants;
import net.zodac.folding.test.integration.util.rest.request.HardwareUtils;
import net.zodac.folding.test.integration.util.rest.request.StubbedFoldingEndpointUtils;
import net.zodac.folding.test.integration.util.rest.request.TeamCompetitionStatsUtils;
import net.zodac.folding.test.integration.util.rest.request.TeamUtils;
import net.zodac.folding.test.integration.util.rest.request.UserUtils;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for the {@code Team Competition} stats calculation.
 *
 * <p>
 * Since the TC stats are done on the full system (meaning all {@link Team}s), we wipe the system before each test with a {@link BeforeEach} method.
 */
class TeamCompetitionStatsTest {

    @BeforeEach
    void setUp() throws FoldingRestException {
        cleanSystemForComplexTests();
    }

    @AfterAll
    static void tearDown() throws FoldingRestException {
        cleanSystemForComplexTests();
    }

    @Test
    void whenNoTeamsExistInTheSystem_thenResponseIsReturnedWithNoStats_andNoTeams() throws FoldingRestException {
        final HttpResponse<String> response = TEAM_COMPETITION_REQUEST_SENDER.getStats();

        assertThat(response.statusCode())
            .as("Did not receive a 200_OK HTTP response: %s", response.body())
            .isEqualTo(HttpURLConnection.HTTP_OK);

        final AllTeamsSummary result = TeamCompetitionStatsResponseParser.getStats(response);

        assertThat(result.teams())
            .as("Expected no teams: %s", result)
            .isEmpty();

        assertThat(result.competitionSummary().totalPoints())
            .as("Expected no points: %s", result)
            .isZero();

        assertThat(result.competitionSummary().totalMultipliedPoints())
            .as("Expected no multiplied points: %s", result)
            .isZero();

        assertThat(result.competitionSummary().totalUnits())
            .as("Expected no units: %s", result)
            .isZero();
    }

    @Test
    void whenNoTeamsExistInTheSystem_thenResponseIsReturnedWithNoSummaryStats() throws FoldingRestException {
        final HttpResponse<String> response = TEAM_COMPETITION_REQUEST_SENDER.getSummaryStats();

        assertThat(response.statusCode())
            .as("Did not receive a 200_OK HTTP response: %s", response.body())
            .isEqualTo(HttpURLConnection.HTTP_OK);

        final CompetitionSummary result = TeamCompetitionStatsResponseParser.getSummaryStats(response);

        assertThat(result.totalPoints())
            .as("Expected no points: %s", result)
            .isZero();

        assertThat(result.totalMultipliedPoints())
            .as("Expected no multiplied points: %s", result)
            .isZero();

        assertThat(result.totalUnits())
            .as("Expected no units: %s", result)
            .isZero();
    }

    @Test
    void whenOneTeamExistsWithOneUser_andUserEarnsStats_thenUserAndTeamAndSummaryStartWithNoStats_thenAllIncrementAsUserPointsIncrease()
        throws FoldingRestException {
        final Team team = TeamUtils.create(generateTeam());
        final User user = UserUtils.create(generateUserWithTeamId(team.id()));

        final AllTeamsSummary resultBeforeStats = TeamCompetitionStatsUtils.getStats();

        assertStatsOfOnlyUser(resultBeforeStats, team, user, 0L, 0);

        final long newPoints = 10_000L;
        StubbedFoldingEndpointUtils.addPoints(user, newPoints);

        final int newUnits = 5;
        StubbedFoldingEndpointUtils.addUnits(user, newUnits);

        final HttpResponse<Void> response = TEAM_COMPETITION_REQUEST_SENDER.manualUpdate(ADMIN_USER.userName(), ADMIN_USER.password());
        assertThat(response.statusCode())
            .as("Did not receive a 200_OK HTTP response: %s", response.body())
            .isEqualTo(HttpURLConnection.HTTP_OK);

        final AllTeamsSummary resultAfterStats = TeamCompetitionStatsUtils.getStats();

        assertStatsOfOnlyUser(resultAfterStats, team, user, newPoints, newUnits);
    }

    @Test
    void whenOneTeamExistsWithTwoUser_andUserEarnsStats_thenBothUsersStartAtRank1_thenRanksUpdateCorrectlyAsUsersEarnStats()
        throws FoldingRestException {
        final Team team = TeamUtils.create(generateTeam());
        final User firstUser = UserUtils.create(generateUserWithTeamIdAndCategory(team.id(), Category.AMD_GPU));
        final User secondUser = UserUtils.create(generateUserWithTeamIdAndCategory(team.id(), Category.NVIDIA_GPU));

        final AllTeamsSummary result = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummary = getTeamFromCompetition(result, team.teamName());
        final Collection<UserSummary> activeUserSummaries = teamSummary.activeUsers();

        assertThat(activeUserSummaries)
            .as("Expected exactly 2 active users: %s", teamSummary)
            .hasSize(2);

        final UserSummary firstUserSummary = getActiveUserFromTeam(teamSummary, firstUser.displayName());
        final UserSummary secondUserSummary = getActiveUserFromTeam(teamSummary, secondUser.displayName());

        assertThat(firstUserSummary.rankInTeam())
            .as("Expected first user to be rank 1: %s", firstUserSummary)
            .isEqualTo(1);

        assertThat(secondUserSummary.rankInTeam())
            .as("Expected second user to be rank 1: %s", secondUserSummary)
            .isEqualTo(1);

        StubbedFoldingEndpointUtils.addPoints(firstUser, 10_000L);
        StubbedFoldingEndpointUtils.addUnits(firstUser, 10);
        manuallyUpdateStats();

        final AllTeamsSummary resultAfterFirstUpdate = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummaryAfterFirstUpdate = getTeamFromCompetition(resultAfterFirstUpdate, team.teamName());
        final UserSummary firstUserSummaryAfterFirstUpdate = getActiveUserFromTeam(teamSummaryAfterFirstUpdate, firstUser.displayName());
        final UserSummary secondUserSummaryAfterFirstUpdate = getActiveUserFromTeam(teamSummaryAfterFirstUpdate, secondUser.displayName());

        assertThat(firstUserSummaryAfterFirstUpdate.rankInTeam())
            .as("Expected first user to be rank 1: %s", teamSummaryAfterFirstUpdate)
            .isEqualTo(1);

        assertThat(secondUserSummaryAfterFirstUpdate.rankInTeam())
            .as("Expected second user to be rank 2: %s", teamSummaryAfterFirstUpdate)
            .isEqualTo(2);

        StubbedFoldingEndpointUtils.addPoints(secondUser, 20_000L);
        StubbedFoldingEndpointUtils.addUnits(secondUser, 20);
        manuallyUpdateStats();

        final AllTeamsSummary resultAfterSecondUpdate = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummaryAfterSecondUpdate = getTeamFromCompetition(resultAfterSecondUpdate, team.teamName());
        final UserSummary firstUserSummaryAfterSecondUpdate = getActiveUserFromTeam(teamSummaryAfterSecondUpdate, firstUser.displayName());
        final UserSummary secondUserSummaryAfterSecondUpdate = getActiveUserFromTeam(teamSummaryAfterSecondUpdate, secondUser.displayName());

        assertThat(firstUserSummaryAfterSecondUpdate.rankInTeam())
            .as("Expected first user to be rank 2: %s", firstUserSummaryAfterSecondUpdate)
            .isEqualTo(2);

        assertThat(secondUserSummaryAfterSecondUpdate.rankInTeam())
            .as("Expected second user to be rank 1: %s", secondUserSummaryAfterSecondUpdate)
            .isEqualTo(1);
    }

    @Test
    void whenTwoTeamsExistsWithOneUserEach_andUserEarnsStats_thenBothTeamsStartAtRank1_thenTeamRanksUpdateCorrectlyAsUsersEarnStats()
        throws FoldingRestException {
        final Team firstTeam = TeamUtils.create(generateTeam());
        final User firstUser = UserUtils.create(generateUserWithTeamId(firstTeam.id()));

        final Team secondTeam = TeamUtils.create(generateTeam());
        final User secondUser = UserUtils.create(generateUserWithTeamId(secondTeam.id()));

        final AllTeamsSummary result = TeamCompetitionStatsUtils.getStats();
        assertThat(result.teams())
            .as("Expected exactly 2 teams: %s", result)
            .hasSize(2);

        assertRank(result, firstTeam, 1);
        assertRank(result, secondTeam, 1);

        StubbedFoldingEndpointUtils.addPoints(firstUser, 10_000L);
        StubbedFoldingEndpointUtils.addUnits(firstUser, 10);
        manuallyUpdateStats();

        final AllTeamsSummary resultAfterFirstUpdate = TeamCompetitionStatsUtils.getStats();
        assertRank(resultAfterFirstUpdate, firstTeam, 1);
        assertRank(resultAfterFirstUpdate, secondTeam, 2);

        StubbedFoldingEndpointUtils.addPoints(secondUser, 20_000L);
        StubbedFoldingEndpointUtils.addUnits(secondUser, 20);
        manuallyUpdateStats();

        final AllTeamsSummary resultAfterSecondUpdate = TeamCompetitionStatsUtils.getStats();
        assertRank(resultAfterSecondUpdate, firstTeam, 2);
        assertRank(resultAfterSecondUpdate, secondTeam, 1);

        final HttpResponse<String> summaryResultAfterSecondUpdate = TEAM_COMPETITION_REQUEST_SENDER.getSummaryStats();
        final CompetitionSummary summaryResult = TeamCompetitionStatsResponseParser.getSummaryStats(summaryResultAfterSecondUpdate);

        assertThat(summaryResult)
            .as("Expected summary stats to be same as competition stats")
            .isEqualTo(resultAfterSecondUpdate.competitionSummary());

        assertThat(summaryResult.totalMultipliedPoints())
            .isEqualTo(30_000L);

        assertThat(summaryResult.totalUnits())
            .isEqualTo(30);
    }

    @Test
    void whenTeamExistsWithOneUser_andUserHasHardwareMultiplier_thenUserPointsAreMultipliedCorrectly_andUserUnitsAreNotImpacted()
        throws FoldingRestException {
        final double hardwareMultiplier = 2.00d;
        final int hardwareId = HardwareUtils.create(generateHardwareWithMultiplier(hardwareMultiplier)).id();
        final Team team = TeamUtils.create(generateTeam());

        final UserRequest user = generateUserWithHardwareIdAndTeamId(hardwareId, team.id());
        final User createdUser = UserUtils.create(user);

        final long newPoints = 20_000L;
        final int newUnits = 20;
        StubbedFoldingEndpointUtils.addPoints(createdUser, newPoints);
        StubbedFoldingEndpointUtils.addUnits(createdUser, newUnits);
        manuallyUpdateStats();

        final AllTeamsSummary result = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummary = getTeamFromCompetition(result, team.teamName());
        final UserSummary userSummary = getActiveUserFromTeam(teamSummary, user.displayName());

        assertThat(userSummary.multipliedPoints())
            .as("Expected user multiplied points to be new points * hardware multiplier: %s", userSummary)
            .isEqualTo(Math.round(newPoints * hardwareMultiplier));

        assertThat(userSummary.points())
            .as("Expected user points to not be multiplied: %s", userSummary)
            .isEqualTo(newPoints);

        assertThat(userSummary.units())
            .as("Expected user units to not be multiplied: %s", userSummary)
            .isEqualTo(newUnits);
    }

    @Test
    void whenTeamExistsWithOneUser_andUserIsUpdatedWithNewHardwareMultiplier_thenOriginalPointsAreNotChanged_andNewPointsAreMultipliedCorrectly()
        throws FoldingRestException {
        final Hardware createdHardware = HardwareUtils.create(generateHardware());
        final Team team = TeamUtils.create(generateTeam());

        final UserRequest user = generateUserWithHardwareIdAndTeamId(createdHardware.id(), team.id());
        final User createdUser = UserUtils.create(user);

        final long firstPoints = 10_000L;
        StubbedFoldingEndpointUtils.addPoints(createdUser, firstPoints);
        manuallyUpdateStats();

        final AllTeamsSummary result = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummary = getTeamFromCompetition(result, team.teamName());
        final UserSummary userSummary = getActiveUserFromTeam(teamSummary, user.displayName());

        assertThat(userSummary.multipliedPoints())
            .as("Expected user multiplied points to not be multiplied: %s", userSummary)
            .isEqualTo(firstPoints);

        assertThat(userSummary.points())
            .as("Expected user points to not be multiplied: %s", userSummary)
            .isEqualTo(firstPoints);

        // Change the multiplier on the hardware, no need to update the user
        final HardwareRequest updatedHardware = new HardwareRequest(
            createdHardware.hardwareName(),
            createdHardware.displayName(),
            createdHardware.hardwareMake().toString(),
            createdHardware.hardwareType().toString(),
            2.00d,
            createdHardware.averagePpd()
        );

        HARDWARE_REQUEST_SENDER.update(createdHardware.id(), updatedHardware, ADMIN_USER.userName(), ADMIN_USER.password());

        final long secondPoints = 5_000L;
        StubbedFoldingEndpointUtils.addPoints(createdUser, secondPoints);
        manuallyUpdateStats();

        final AllTeamsSummary resultAfterUpdate = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummaryAfterUpdate = getTeamFromCompetition(resultAfterUpdate, team.teamName());
        final UserSummary userSummaryAfterUpdate = getActiveUserFromTeam(teamSummaryAfterUpdate, user.displayName());

        assertThat(userSummaryAfterUpdate.points())
            .as("Expected user points to not be multiplied: %s", userSummaryAfterUpdate)
            .isEqualTo(firstPoints + secondPoints);

        assertThat(userSummaryAfterUpdate.multipliedPoints())
            .as("Expected user multiplied points to be multiplied only after the second update: %s", userSummaryAfterUpdate)
            .isEqualTo(firstPoints + (Math.round(secondPoints * updatedHardware.multiplier())));
    }

    @Test
    void whenTeamExistsWithOneUser_andUserIsUpdatedWithNewHardware_thenOriginalPointsAreNotChanged_andNewPointsAreMultipliedCorrectly()
        throws FoldingRestException {
        final int hardwareId = HardwareUtils.create(generateHardware()).id();
        final Team team = TeamUtils.create(generateTeam());

        final UserRequest user = generateUserWithHardwareIdAndTeamId(hardwareId, team.id());
        final User createdUser = UserUtils.create(user);

        final long firstPoints = 10_000L;
        StubbedFoldingEndpointUtils.addPoints(createdUser, firstPoints);
        manuallyUpdateStats();

        final AllTeamsSummary result = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummary = getTeamFromCompetition(result, team.teamName());
        final UserSummary userSummary = getActiveUserFromTeam(teamSummary, user.displayName());

        assertThat(userSummary.multipliedPoints())
            .as("Expected user multiplied points to not be multiplied: %s", userSummary)
            .isEqualTo(firstPoints);

        assertThat(userSummary.points())
            .as("Expected user points to not be multiplied: %s", userSummary)
            .isEqualTo(firstPoints);

        // Update the user with a new hardware with a multiplier
        final HardwareRequest hardwareWithMultiplier = generateHardwareWithMultiplier(2.00d);
        final int hardwareWithMultiplierId = HardwareUtils.create(hardwareWithMultiplier).id();
        final UserRequest userUpdatedWithMultiplier = new UserRequest(
            user.foldingUserName(),
            user.displayName(),
            user.passkey(),
            user.category(),
            null,
            null,
            hardwareWithMultiplierId,
            user.teamId(),
            false
        );

        USER_REQUEST_SENDER.update(createdUser.id(), userUpdatedWithMultiplier, ADMIN_USER.userName(), ADMIN_USER.password());

        final long secondPoints = 5_000L;
        StubbedFoldingEndpointUtils.addPoints(createdUser, secondPoints);
        manuallyUpdateStats();

        final AllTeamsSummary resultAfterUpdate = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummaryAfterUpdate = getTeamFromCompetition(resultAfterUpdate, team.teamName());
        final UserSummary userSummaryAfterUpdate = getActiveUserFromTeam(teamSummaryAfterUpdate, userUpdatedWithMultiplier.displayName());

        assertThat(userSummaryAfterUpdate.multipliedPoints())
            .as("Expected user multiplied points to be multiplied only after the second update: %s", userSummaryAfterUpdate)
            .isEqualTo(firstPoints + (Math.round(secondPoints * hardwareWithMultiplier.multiplier())));

        assertThat(userSummaryAfterUpdate.points())
            .as("Expected user points to not be multiplied: %s", userSummaryAfterUpdate)
            .isEqualTo(firstPoints + secondPoints);
    }

    @Test
    void whenTeamExistsWithUsers_andUserIsDeletedAndReAdded_thenOriginalStatsRemainOnTeam_andNewStatsWhileDeletedAreNotAdded_andStatsAfterAreCounted()
        throws FoldingRestException {
        final Team team = TeamUtils.create(generateTeam());
        final User firstUser = UserUtils.create(generateUserWithTeamIdAndCategory(team.id(), Category.AMD_GPU));

        final UserRequest userToRetire = generateUserWithTeamIdAndCategory(team.id(), Category.NVIDIA_GPU);
        final User createdUserToRetire = UserUtils.create(userToRetire);

        final long firstPoints = 10_000L;
        earnPoints(firstPoints, firstUser, createdUserToRetire);

        final AllTeamsSummary result = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummary = getTeamFromCompetition(result, team.teamName());

        assertNumberOfUsers(teamSummary, 2, 0);

        deleteUser(createdUserToRetire);

        final long secondPoints = 8_000L;
        earnPoints(secondPoints, firstUser, createdUserToRetire);

        final AllTeamsSummary resultAfterRetirement = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummaryAfterRetirement = getTeamFromCompetition(resultAfterRetirement, team.teamName());

        assertThat(teamSummaryAfterRetirement.teamMultipliedPoints())
            .as("Expected team to have points from first update for both users, then second update only for the first user: %s",
                teamSummaryAfterRetirement)
            .isEqualTo(firstPoints + firstPoints + secondPoints);

        assertNumberOfUsers(teamSummaryAfterRetirement, 1, 1);

        assertActiveUserPoints(teamSummaryAfterRetirement, firstUser.displayName(), firstPoints + secondPoints);
        assertRetiredUserPoints(teamSummaryAfterRetirement, userToRetire.displayName(), firstPoints);

        UserUtils.create(userToRetire);
        final long thirdPoints = 14_000L;
        earnPoints(thirdPoints, firstUser, createdUserToRetire);

        final AllTeamsSummary resultAfterUnretirement = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummaryAfterUnretirement = getTeamFromCompetition(resultAfterUnretirement, team.teamName());

        assertThat(teamSummaryAfterUnretirement.teamMultipliedPoints())
            .as("Expected team to have points from first update for both users, second update for the first user, third update for both users: %s",
                teamSummaryAfterUnretirement)
            .isEqualTo(firstPoints + firstPoints + secondPoints + thirdPoints + thirdPoints);

        assertNumberOfUsers(teamSummaryAfterUnretirement, 2, 1);
        assertActiveUserPoints(teamSummaryAfterUnretirement, firstUser.displayName(), firstPoints + secondPoints + thirdPoints);
        assertActiveUserPoints(teamSummaryAfterUnretirement, userToRetire.displayName(), thirdPoints);
        assertRetiredUserPoints(teamSummaryAfterUnretirement, userToRetire.displayName(), firstPoints);
    }

    @Test
    void whenTeamExistsWithUsers_andUserIsDeleted_andUserIsReAddedToNewTeam_thenOriginalStatsRemainOnFirstTeam_andNewTeamGetsStatsAfterUnretirement()
        throws FoldingRestException {
        final Team originalTeam = TeamUtils.create(generateTeam());

        UserUtils.create(generateUserWithTeamIdAndCategory(originalTeam.id(), Category.NVIDIA_GPU));
        final UserRequest userToRetire = generateUserWithTeamIdAndCategory(originalTeam.id(), Category.AMD_GPU);
        final User createdUserToRetire = UserUtils.create(userToRetire);

        final Team newTeam = TeamUtils.create(generateTeam());
        UserUtils.create(generateUserWithTeamIdAndCategory(newTeam.id(), Category.NVIDIA_GPU));

        final long firstPoints = 10_000L;
        earnPoints(firstPoints, createdUserToRetire);

        final AllTeamsSummary result = TeamCompetitionStatsUtils.getStats();
        final TeamSummary originalTeamSummary = getTeamFromCompetition(result, originalTeam.teamName());
        final TeamSummary newTeamSummary = getTeamFromCompetition(result, newTeam.teamName());

        assertNumberOfUsers(originalTeamSummary, 2, 0);
        assertNumberOfUsers(newTeamSummary, 1, 0);

        deleteUser(createdUserToRetire);

        final long secondPoints = 8_000L;
        earnPoints(secondPoints, createdUserToRetire);

        final UserRequest userToRetireWithNewTeamId = new UserRequest(
            userToRetire.foldingUserName(),
            userToRetire.displayName(),
            userToRetire.passkey(),
            userToRetire.category(),
            null,
            null,
            userToRetire.hardwareId(),
            newTeam.id(),
            false
        );
        UserUtils.create(userToRetireWithNewTeamId);

        final long thirdPoints = 14_000L;
        earnPoints(thirdPoints, createdUserToRetire);

        final AllTeamsSummary resultAfterUnretirement = TeamCompetitionStatsUtils.getStats();
        final TeamSummary originalTeamSummaryAfterUnretirement = getTeamFromCompetition(resultAfterUnretirement, originalTeam.teamName());
        final TeamSummary newTeamSummaryAfterUnretirement = getTeamFromCompetition(resultAfterUnretirement, newTeam.teamName());

        assertNumberOfUsers(originalTeamSummaryAfterUnretirement, 1, 1);
        assertNumberOfUsers(newTeamSummaryAfterUnretirement, 2, 0);

        assertThat(originalTeamSummaryAfterUnretirement.teamMultipliedPoints())
            .as("Expected original team to points from before retirement only: %s", originalTeamSummaryAfterUnretirement)
            .isEqualTo(firstPoints);

        assertThat(newTeamSummaryAfterUnretirement.teamMultipliedPoints())
            .as("Expected new team to points from after unretirement only: %s", originalTeamSummaryAfterUnretirement)
            .isEqualTo(thirdPoints);

        assertRetiredUserPoints(originalTeamSummaryAfterUnretirement, userToRetireWithNewTeamId.displayName(), firstPoints);
        assertActiveUserPoints(newTeamSummaryAfterUnretirement, userToRetireWithNewTeamId.displayName(), thirdPoints);
    }

    @Test
    void whenOneTeamHasOneUser_andUserHasOffsetApplied_thenUserOffsetIsAppendedToStats() throws FoldingRestException {
        final Team team = TeamUtils.create(generateTeam());
        final User user = UserUtils.create(generateUserWithTeamId(team.id()));

        final long firstPoints = 2_500L;
        StubbedFoldingEndpointUtils.addPoints(user, firstPoints);
        manuallyUpdateStats();

        final long pointsOffset = 1_000L;
        offsetUserPoints(user, pointsOffset);

        final AllTeamsSummary result = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummary = getTeamFromCompetition(result, team.teamName());
        final UserSummary userSummary = getActiveUserFromTeam(teamSummary, user.displayName());

        assertThat(userSummary.points())
            .as("Expected user points to be stats, plus offset: %s", userSummary)
            .isEqualTo(firstPoints + pointsOffset);

        assertThat(userSummary.multipliedPoints())
            .as("Expected user multiplied points to be stats, plus offset: %s", userSummary)
            .isEqualTo(pointsOffset + firstPoints);
    }

    @Test
    void whenOneTeamHasOneUser_andUserHasMultipleOffsetsApplied_thenUserOffsetIsAppendedToStats() throws FoldingRestException {
        final Team team = TeamUtils.create(generateTeam());
        final User user = UserUtils.create(generateUserWithTeamId(team.id()));

        final long initialPoints = 2_500L;
        StubbedFoldingEndpointUtils.addPoints(user, initialPoints);
        manuallyUpdateStats();

        final long firstPointsOffset = 1_000L;
        offsetUserPoints(user, firstPointsOffset);

        final AllTeamsSummary resultAfterFirstOffset = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummaryAfterFirstOffset = getTeamFromCompetition(resultAfterFirstOffset, team.teamName());
        final UserSummary userSummaryAfterFirstOffset = getActiveUserFromTeam(teamSummaryAfterFirstOffset, user.displayName());

        assertThat(userSummaryAfterFirstOffset.points())
            .as("Expected user points to be stats, plus first offset: %s", userSummaryAfterFirstOffset)
            .isEqualTo(initialPoints + firstPointsOffset);

        assertThat(userSummaryAfterFirstOffset.multipliedPoints())
            .as("Expected user multiplied points to be stats, plus first offset: %s", userSummaryAfterFirstOffset)
            .isEqualTo(initialPoints + firstPointsOffset);

        final long secondPointsOffset = 250L;
        offsetUserPoints(user, secondPointsOffset);

        final AllTeamsSummary resultAfterSecondOffset = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummaryAfterSecondOffset = getTeamFromCompetition(resultAfterSecondOffset, team.teamName());
        final UserSummary userSummaryAfterSecondOffset = getActiveUserFromTeam(teamSummaryAfterSecondOffset, user.displayName());

        assertThat(userSummaryAfterSecondOffset.points())
            .as("Expected user points to be stats, plus both offsets: %s", userSummaryAfterSecondOffset)
            .isEqualTo(initialPoints + firstPointsOffset + secondPointsOffset);

        assertThat(userSummaryAfterSecondOffset.multipliedPoints())
            .as("Expected user multiplied points to be stats, plus both offsets: %s", userSummaryAfterSecondOffset)
            .isEqualTo(initialPoints + firstPointsOffset + secondPointsOffset);
    }

    @Test
    void whenOneTeamHasOneUser_andUserHasOffsetApplied_andOffsetIsNegative_andOffsetIsGreaterThanCurrentUserStats_thenUserHasZeroStats()
        throws FoldingRestException {
        final Team team = TeamUtils.create(generateTeam());
        final User user = UserUtils.create(generateUserWithTeamId(team.id()));

        final long firstPoints = 2_500L;
        StubbedFoldingEndpointUtils.addPoints(user, firstPoints);
        manuallyUpdateStats();

        final long pointsOffset = -20_000L;
        offsetUserPoints(user, pointsOffset);

        final AllTeamsSummary result = TeamCompetitionStatsUtils.getStats();
        final TeamSummary teamSummary = getTeamFromCompetition(result, team.teamName());
        final UserSummary userSummary = getActiveUserFromTeam(teamSummary, user.displayName());

        assertThat(userSummary.points())
            .as("Expected user points to be 0: %s", userSummary)
            .isZero();

        assertThat(userSummary.multipliedPoints())
            .as("Expected user multiplied points to be 0: %s", userSummary)
            .isZero();
    }

    @Test
    void whenOneTeamExistsWithOneUser_andUserEarnsStats_thenUserStartsWithNoStats_thenIncrementsAsUserPointsIncrease() throws FoldingRestException {
        final User user = UserUtils.create(generateUser());
        final int userId = user.id();

        manuallyUpdateStats();
        final UserSummary resultBeforeStats = TeamCompetitionStatsUtils.getStatsForUser(userId);

        assertThat(resultBeforeStats.points())
            .as("Expected no points: %s", resultBeforeStats)
            .isZero();

        assertThat(resultBeforeStats.multipliedPoints())
            .as("Expected no multiplied points: %s", resultBeforeStats)
            .isZero();

        assertThat(resultBeforeStats.units())
            .as("Expected no units: %s", resultBeforeStats)
            .isZero();

        final long newPoints = 10_000L;
        StubbedFoldingEndpointUtils.addPoints(user, newPoints);

        final int newUnits = 5;
        StubbedFoldingEndpointUtils.addUnits(user, newUnits);

        manuallyUpdateStats();

        final UserSummary resultAfterStats = TeamCompetitionStatsUtils.getStatsForUser(userId);

        assertThat(resultAfterStats.points())
            .as("Expected updated points: %s", resultAfterStats)
            .isEqualTo(newPoints);

        assertThat(resultAfterStats.multipliedPoints())
            .as("Expected updated multiplied points: %s", resultAfterStats)
            .isEqualTo(newPoints);

        assertThat(resultAfterStats.units())
            .as("Expected updated units: %s", resultAfterStats)
            .isEqualTo(newUnits);
    }

    @Test
    void whenGettingStatsForUser_andUserRankIs2ndInTeamBut3rdInCompetition_thenResponseHasTeamRankListed() throws FoldingRestException {
        final Team mainTeam = TeamUtils.create(generateTeam());
        final User firstInTeamFirstRank = UserUtils.create(generateUserWithTeamIdAndCategory(mainTeam.id(), Category.AMD_GPU));

        final User secondInTeamThirdRank = UserUtils.create(generateUserWithTeamIdAndCategory(mainTeam.id(), Category.NVIDIA_GPU));
        final int secondInTeamThirdRankId = secondInTeamThirdRank.id();

        final Team otherTeam = TeamUtils.create(generateTeam());
        final User firstInTeamSecondRank = UserUtils.create(generateUserWithTeamId(otherTeam.id()));

        manuallyUpdateStats();
        final UserSummary resultBeforeStats = TeamCompetitionStatsUtils.getStatsForUser(secondInTeamThirdRankId);
        assertThat(resultBeforeStats.rankInTeam())
            .as("Expected all users to start at rank 1: %s", resultBeforeStats)
            .isEqualTo(1);

        StubbedFoldingEndpointUtils.addPoints(firstInTeamFirstRank, 10_000L);
        StubbedFoldingEndpointUtils.addPoints(secondInTeamThirdRank, 1_000L);
        StubbedFoldingEndpointUtils.addPoints(firstInTeamSecondRank, 5_000L);
        manuallyUpdateStats();

        final UserSummary resultAfterStats = TeamCompetitionStatsUtils.getStatsForUser(secondInTeamThirdRankId);
        assertThat(resultAfterStats.rankInTeam())
            .as("Expected user to be third rank, but second in team: %s", resultBeforeStats)
            .isEqualTo(2);
    }

    @Test
    void whenGettingStatsForUser_givenNonExistingUserId_thenResponseHas404Status() throws FoldingRestException {
        final HttpResponse<String> response = TEAM_COMPETITION_REQUEST_SENDER.getStatsForUser(TestConstants.NON_EXISTING_ID);
        assertThat(response.statusCode())
            .as("Did not receive a 404_NOT_FOUND HTTP response: %s", response.body())
            .isEqualTo(HttpURLConnection.HTTP_NOT_FOUND);
    }

    @Test
    void whenGettingStatsForUser_givenAnInvalidUserId_thenResponseHas400Status() throws IOException, InterruptedException {
        final HttpRequest request = HttpRequest.newBuilder()
            .GET()
            .uri(URI.create(FOLDING_URL + "/stats/users/" + TestConstants.INVALID_FORMAT_ID))
            .header(RestHeader.CONTENT_TYPE.headerName(), ContentType.JSON.contentTypeValue())
            .build();

        final HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode())
            .as("Did not receive a 400_BAD_REQUEST HTTP response: %s", response.body())
            .isEqualTo(HttpURLConnection.HTTP_BAD_REQUEST);

        assertThat(response.body())
            .as("Did not receive valid error message: %s", response.body())
            .contains("not a valid format");
    }

    @Test
    void whenPatchingUserWithPointsOffsets_givenThePayloadIsValid_thenResponseHas200Status() throws FoldingRestException {
        final Hardware hardware = HardwareUtils.create(generateHardware());
        final UserRequest user = generateUserWithHardwareId(hardware.id());

        final int userId = UserUtils.create(user).id();
        final HttpResponse<Void> patchResponse = TEAM_COMPETITION_REQUEST_SENDER
            .offset(userId, 100L, Math.round(100L * hardware.multiplier()), 10, ADMIN_USER.userName(), ADMIN_USER.password());
        assertThat(patchResponse.statusCode())
            .as("Was not able to patch user: %s", patchResponse.body())
            .isEqualTo(HttpURLConnection.HTTP_OK);
    }

    @Test
    void whenPatchingUserWithPointsOffsets_givenNonExistingUserId_thenResponseHas404Status() throws FoldingRestException {
        final HttpResponse<Void> response = TEAM_COMPETITION_REQUEST_SENDER.offset(TestConstants.NON_EXISTING_ID, 100L, 1_000L, 10,
            ADMIN_USER.userName(), ADMIN_USER.password());
        assertThat(response.statusCode())
            .as("Was able to patch user, was expected user to not be found: %s", response.body())
            .isEqualTo(HttpURLConnection.HTTP_NOT_FOUND);
    }

    @Test
    void whenPatchingUserWithPointsOffsets_givenAnInvalidUserId_thenResponseHas400Status() throws IOException, InterruptedException {
        final HttpRequest request = HttpRequest.newBuilder()
            .method("PATCH", HttpRequest.BodyPublishers.noBody())
            .uri(URI.create(FOLDING_URL + "/stats/users/" + TestConstants.INVALID_FORMAT_ID))
            .header(RestHeader.CONTENT_TYPE.headerName(), ContentType.JSON.contentTypeValue())
            .header(RestHeader.AUTHORIZATION.headerName(), encodeBasicAuthentication(ADMIN_USER.userName(), ADMIN_USER.password()))
            .build();

        final HttpResponse<Void> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.discarding());
        assertThat(response.statusCode())
            .as("Did not receive a 400_BAD_REQUEST HTTP response: %s", response.body())
            .isEqualTo(HttpURLConnection.HTTP_BAD_REQUEST);
    }

    @Test
    void whenPatchingUserWithPointsOffsets_givenNoAuthentication_thenRequestFails_andResponseHas401Status()
        throws FoldingRestException, IOException, InterruptedException {
        final Hardware hardware = HardwareUtils.create(generateHardware());
        final UserRequest user = generateUserWithHardwareId(hardware.id());

        final int userId = UserUtils.create(user).id();

        final OffsetTcStats offsetTcStats = OffsetTcStats.create(100L, Math.round(100L * hardware.multiplier()), 10);
        final HttpRequest request = HttpRequest.newBuilder()
            .method("PATCH", HttpRequest.BodyPublishers.ofString(RestUtilConstants.JSON_MAPPER.writeValueAsString(offsetTcStats)))
            .uri(URI.create(FOLDING_URL + "/stats/users/" + userId))
            .header(RestHeader.CONTENT_TYPE.headerName(), ContentType.JSON.contentTypeValue())
            .build();

        final HttpResponse<Void> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.discarding());
        assertThat(response.statusCode())
            .as("Did not receive a 401_UNAUTHORIZED HTTP response: %s", response.body())
            .isEqualTo(HttpURLConnection.HTTP_UNAUTHORIZED);
    }

    @Test
    void whenPatchingUserWithPointsOffsets_givenEmptyPayload_thenRequestFails_andResponseHas400Status()
        throws IOException, InterruptedException, FoldingRestException {
        final Hardware hardware = HardwareUtils.create(generateHardware());
        final UserRequest user = generateUserWithHardwareId(hardware.id());
        final int userId = UserUtils.create(user).id();

        final HttpRequest request = HttpRequest.newBuilder()
            .method("PATCH", HttpRequest.BodyPublishers.noBody())
            .uri(URI.create(FOLDING_URL + "/stats/users/" + userId))
            .header(RestHeader.CONTENT_TYPE.headerName(), ContentType.JSON.contentTypeValue())
            .header("Authorization", encodeBasicAuthentication(ADMIN_USER.userName(), ADMIN_USER.password()))
            .build();

        final HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode())
            .as("Did not receive a 400_BAD_REQUEST HTTP response: %s", response.body())
            .isEqualTo(HttpURLConnection.HTTP_BAD_REQUEST);
    }

    @Test
    void whenChangingHardwareMultiplier_givenUserIsUsingHardware_andUserHasAnOffsetApplied_andAnotherOffsetIsAdded_thenInitialOffsetShouldBeIgnored()
        throws FoldingRestException {
        final Hardware hardware = HardwareUtils.create(generateHardwareWithMultiplier(1.00d));
        final Team team = TeamUtils.create(generateTeam());
        final User user = UserUtils.create(generateUserWithHardwareIdAndTeamId(hardware.id(), team.id()));

        final long firstPoints = 10_000L;
        StubbedFoldingEndpointUtils.addPoints(user, firstPoints);
        manuallyUpdateStats();

        final UserSummary userAfterFirstUpdate = getCurrentStats(team, user);

        assertThat(userAfterFirstUpdate.points())
            .as("Expected initial points for user: %s", userAfterFirstUpdate)
            .isEqualTo(firstPoints);

        final long firstOffsetPoints = 2_000L;
        offsetUserPoints(user, firstOffsetPoints);

        final UserSummary userAfterSecondUpdate = getCurrentStats(team, user);

        assertThat(userAfterSecondUpdate.points())
            .as("Expected initial points, plus first offset points for user: %s", userAfterSecondUpdate)
            .isEqualTo(firstPoints + firstOffsetPoints);

        // Update hardware, should clear all offsets from the user
        final double newMultiplier = 2.00d;
        final HardwareRequest updatedHardware = new HardwareRequest(
            hardware.hardwareName(),
            hardware.displayName(),
            hardware.hardwareMake().toString(),
            hardware.hardwareType().toString(),
            newMultiplier,
            hardware.averagePpd()
        );
        final HttpResponse<String> hardwareUpdateResponse =
            HARDWARE_REQUEST_SENDER.update(hardware.id(), updatedHardware, ADMIN_USER.userName(), ADMIN_USER.password());
        assertThat(hardwareUpdateResponse.statusCode())
            .as("Did not receive a 200_OK HTTP response: %s", hardwareUpdateResponse.body())
            .isEqualTo(HttpURLConnection.HTTP_OK);

        final long secondPoints = 333L;
        StubbedFoldingEndpointUtils.addPoints(user, secondPoints);
        manuallyUpdateStats();

        final UserSummary userAfterThirdUpdate = getCurrentStats(team, user);

        assertThat(userAfterThirdUpdate.points())
            .as("Expected initial points, plus first offset points, plus second points for user: %s", userAfterThirdUpdate)
            .isEqualTo(firstPoints + firstOffsetPoints + secondPoints);

        final long secondOffsetPoints = 95L;
        offsetUserPoints(user, secondOffsetPoints);

        final UserSummary userAfterFourthUpdate = getCurrentStats(team, user);

        assertThat(userAfterFourthUpdate.points())
            .as("Expected initial points, plus first offset points, plus second points for user: %s", userAfterFourthUpdate)
            .isEqualTo(firstPoints + firstOffsetPoints + secondPoints + secondOffsetPoints);
    }

    @Test
    void whenUserIsUpdated_givenUserChangesTeam_andUserHasStatsOnOldTeam_thenRetiredUserWithStatsAddedToOldTeam_andUserHasNoStatsForNewTeam()
        throws FoldingRestException {
        final Team firstTeam = TeamUtils.create(generateTeam());
        final User firstUser = UserUtils.create(generateUserWithTeamIdAndCategory(firstTeam.id(), Category.AMD_GPU));
        final User secondUser = UserUtils.create(generateUserWithTeamIdAndCategory(firstTeam.id(), Category.NVIDIA_GPU));

        final Team secondTeam = TeamUtils.create(generateTeam());
        final User thirdUser = UserUtils.create(generateUserWithTeamIdAndCategory(secondTeam.id(), Category.NVIDIA_GPU));

        StubbedFoldingEndpointUtils.addPoints(firstUser, 10_000L);
        StubbedFoldingEndpointUtils.addPoints(secondUser, 5_000L);
        StubbedFoldingEndpointUtils.addPoints(thirdUser, 1_000L);
        manuallyUpdateStats();

        final AllTeamsSummary resultAfterFirstUpdate = TeamCompetitionStatsUtils.getStats();
        final TeamSummary firstTeamSummaryAfterFirstUpdate = getTeamFromCompetition(resultAfterFirstUpdate, firstTeam.teamName());
        final TeamSummary secondTeamSummaryAfterFirstUpdate = getTeamFromCompetition(resultAfterFirstUpdate, secondTeam.teamName());

        // The first team has the points of the first and second users, the second team has those of the third
        assertPointsAndNumberOfUsers(firstTeamSummaryAfterFirstUpdate, 15_000L, 2, 0);
        assertPointsAndNumberOfUsers(secondTeamSummaryAfterFirstUpdate, 1_000L, 1, 0);

        final UserRequest updatedFirstUserRequest = new UserRequest(
            firstUser.foldingUserName(),
            firstUser.displayName(),
            firstUser.passkey(),
            firstUser.category().toString(),
            null,
            null,
            firstUser.hardware().id(),
            secondTeam.id(),
            false
        );

        final User updatedFirstUser = UserUtils.update(firstUser.id(), updatedFirstUserRequest);

        final AllTeamsSummary resultAfterSecondUpdate = TeamCompetitionStatsUtils.getStats();
        final TeamSummary firstTeamSummaryAfterSecondUpdate = getTeamFromCompetition(resultAfterSecondUpdate, firstTeam.teamName());
        final TeamSummary secondTeamSummaryAfterSecondUpdate = getTeamFromCompetition(resultAfterSecondUpdate, secondTeam.teamName());

        // The user has moved, but the points have not
        assertPointsAndNumberOfUsers(firstTeamSummaryAfterSecondUpdate, 15_000L, 1, 1);
        assertPointsAndNumberOfUsers(secondTeamSummaryAfterSecondUpdate, 1_000L, 2, 0);

        StubbedFoldingEndpointUtils.addPoints(updatedFirstUser, 10_000L);
        manuallyUpdateStats();

        final AllTeamsSummary resultAfterThirdUpdate = TeamCompetitionStatsUtils.getStats();
        final TeamSummary firstTeamSummaryAfterThirdUpdate = getTeamFromCompetition(resultAfterThirdUpdate, firstTeam.teamName());
        final TeamSummary secondTeamSummaryAfterThirdUpdate = getTeamFromCompetition(resultAfterThirdUpdate, secondTeam.teamName());

        // Only the second team has the new points of the moved user
        assertPointsAndNumberOfUsers(firstTeamSummaryAfterThirdUpdate, 15_000L, 1, 1);
        assertPointsAndNumberOfUsers(secondTeamSummaryAfterThirdUpdate, 11_000L, 2, 0);
    }

    private static UserSummary getCurrentStats(final Team team, final User user) throws FoldingRestException {
        final TeamSummary teamSummary = getTeamFromCompetition(TeamCompetitionStatsUtils.getStats(), team.teamName());
        return getActiveUserFromTeam(teamSummary, user.displayName());
    }

    private static void earnPoints(final long points, final User... users) throws FoldingRestException {
        for (final User user : users) {
            StubbedFoldingEndpointUtils.addPoints(user, points);
        }
        manuallyUpdateStats();
    }

    private static void deleteUser(final User user) throws FoldingRestException {
        final HttpResponse<Void> response = USER_REQUEST_SENDER.delete(user.id(), ADMIN_USER.userName(), ADMIN_USER.password());
        assertThat(response.statusCode())
            .as("Expected user to be deleted: %s", response)
            .isEqualTo(HttpURLConnection.HTTP_OK);
    }

    // The multiplier of the user's hardware is 1, so the multiplied points are the same as the points
    private static void assertStatsOfOnlyUser(final AllTeamsSummary result, final Team team, final User user, final long points, final int units)
        throws FoldingRestException {
        assertThat(result.competitionSummary())
            .as("Unexpected stats for competition: %s", result)
            .extracting(CompetitionSummary::totalPoints, CompetitionSummary::totalMultipliedPoints, CompetitionSummary::totalUnits)
            .containsExactly(points, points, units);
        assertThat(result.teams())
            .as("Expected exactly 1 team: %s", result)
            .hasSize(1);

        final TeamSummary teamSummary = getTeamFromCompetition(result, team.teamName());
        assertThat(teamSummary)
            .as("Unexpected stats for team")
            .extracting(TeamSummary::teamPoints, TeamSummary::teamMultipliedPoints, TeamSummary::teamUnits)
            .containsExactly(points, points, units);
        assertNumberOfUsers(teamSummary, 1, 0);

        assertThat(getActiveUserFromTeam(teamSummary, user.displayName()))
            .as("Unexpected stats for user")
            .extracting(UserSummary::points, UserSummary::multipliedPoints, UserSummary::units)
            .containsExactly(points, points, units);
    }

    private static void assertRank(final AllTeamsSummary result, final Team team, final int expectedRank) throws FoldingRestException {
        assertThat(getTeamFromCompetition(result, team.teamName()).rank())
            .as("Unexpected rank for team '%s': %s", team.teamName(), result)
            .isEqualTo(expectedRank);
    }

    private static void assertPointsAndNumberOfUsers(final TeamSummary teamSummary, final long multipliedPoints, final int active,
        final int retired) {
        assertThat(teamSummary.teamMultipliedPoints())
            .as("Unexpected points for team: %s", teamSummary)
            .isEqualTo(multipliedPoints);
        assertNumberOfUsers(teamSummary, active, retired);
    }

    private static void assertNumberOfUsers(final TeamSummary teamSummary, final int active, final int retired) {
        assertThat(teamSummary.activeUsers())
            .as("Unexpected number of active users: %s", teamSummary)
            .hasSize(active);
        assertThat(teamSummary.retiredUsers())
            .as("Unexpected number of retired users: %s", teamSummary)
            .hasSize(retired);
    }

    private static void assertActiveUserPoints(final TeamSummary teamSummary, final String displayName, final long multipliedPoints)
        throws FoldingRestException {
        assertThat(getActiveUserFromTeam(teamSummary, displayName).multipliedPoints())
            .as("Unexpected points for active user '%s': %s", displayName, teamSummary)
            .isEqualTo(multipliedPoints);
    }

    private static void assertRetiredUserPoints(final TeamSummary teamSummary, final String displayName, final long multipliedPoints)
        throws FoldingRestException {
        assertThat(getRetiredUserFromTeam(teamSummary, displayName).multipliedPoints())
            .as("Unexpected points for retired user '%s': %s", displayName, teamSummary)
            .isEqualTo(multipliedPoints);
    }
}
