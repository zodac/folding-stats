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

package net.zodac.folding.competition;

import jakarta.servlet.http.HttpServletRequest;
import net.zodac.folding.rest.api.tc.request.OffsetTcStatsRequest;
import net.zodac.folding.rest.response.Responses;
import net.zodac.folding.standings.UserSummary;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * REST endpoint for administering the points of the {@code Team Competition}.
 */
public interface CompetitionEndpoint {

    /**
     * {@link PatchMapping} request to update an existing {@link UserSummary} with an {@link OffsetTcStatsRequest}.
     *
     * @param userId               the ID of the {@link UserSummary} to be updated
     * @param offsetTcStatsRequest the {@link OffsetTcStatsRequest} to be applied
     * @param request              the {@link HttpServletRequest}
     * @return {@link Responses#ok()}
     */
    ResponseEntity<Void> updateUserWithOffset(@PathVariable("userId") int userId,
        @RequestBody OffsetTcStatsRequest offsetTcStatsRequest,
        HttpServletRequest request);

    /**
     * {@link PostMapping} request to manually update the {@code Team Competition} stats.
     *
     * @param request the {@link HttpServletRequest}
     * @return {@link Responses#ok()}
     */
    ResponseEntity<Void> updateStats(HttpServletRequest request);

    /**
     * {@link PostMapping} request to manually reset the {@code Team Competition} stats.
     *
     * @return {@link Responses#ok()}
     */
    ResponseEntity<Void> resetStats();
}
