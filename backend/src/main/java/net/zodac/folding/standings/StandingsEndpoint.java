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

package net.zodac.folding.standings;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.zodac.folding.rest.response.Responses;
import net.zodac.folding.user.Category;
import net.zodac.folding.user.User;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * REST endpoint for the standings of the {@code Team Competition}.
 */
public interface StandingsEndpoint {

    /**
     * {@link GetMapping} request to retrieve the {@code Team Competition} simple {@link CompetitionSummary}.
     *
     * @return {@link Responses#ok(Object)} containing the {@link CompetitionSummary}
     */
    ResponseEntity<CompetitionSummary> getCompetitionStats();

    /**
     * {@link GetMapping} request to retrieve the {@code Team Competition} {@link AllTeamsSummary}.
     *
     * @return {@link Responses#ok(Object)} containing the {@link AllTeamsSummary}
     */
    ResponseEntity<AllTeamsSummary> getTeamCompetitionStats();

    /**
     * {@link GetMapping} request to retrieve the {@code Team Competition} {@link UserSummary} for the given {@link User}.
     *
     * @param userId  the ID of the {@link User} whose {@link UserSummary} is to be retrieved
     * @param request the {@link HttpServletRequest}
     * @return {@link Responses#ok(Object)} containing the {@link UserSummary}
     */
    ResponseEntity<UserSummary> getTeamCompetitionStatsForUser(@PathVariable("userId") int userId, HttpServletRequest request);

    /**
     * {@link GetMapping} request to retrieve the {@code Team Competition} {@link TeamLeaderboardEntry}s.
     *
     * @return {@link Responses#ok(Object)} containing the {@link TeamLeaderboardEntry}s
     */
    ResponseEntity<Collection<TeamLeaderboardEntry>> getTeamLeaderboard();

    /**
     * {@link GetMapping} request to retrieve the {@code Team Competition} {@link UserCategoryLeaderboardEntry}s by {@link Category}.
     *
     * @return {@link Responses#ok(Object)} containing the {@link UserCategoryLeaderboardEntry}s
     */
    ResponseEntity<Map<Category, List<UserCategoryLeaderboardEntry>>> getCategoryLeaderboard();
}
