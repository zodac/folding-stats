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

import static net.zodac.folding.rest.response.Responses.ok;
import static net.zodac.folding.rest.util.RequestParameterExtractor.extractParameters;

import jakarta.annotation.security.RolesAllowed;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Collection;
import net.zodac.folding.api.state.SystemState;
import net.zodac.folding.api.tc.stats.OffsetTcStats;
import net.zodac.folding.api.util.LoggerName;
import net.zodac.folding.bean.StatsRepository;
import net.zodac.folding.bean.api.FoldingRepository;
import net.zodac.folding.bean.tc.user.UserStatsParser;
import net.zodac.folding.bean.tc.user.UserStatsResetter;
import net.zodac.folding.hardware.Hardware;
import net.zodac.folding.rest.api.tc.request.OffsetTcStatsRequest;
import net.zodac.folding.rest.util.WriteRequired;
import net.zodac.folding.state.SystemStateManager;
import net.zodac.folding.user.User;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Implementation of {@link CompetitionEndpoint} REST endpoints.
 */
@RestController
@RequestMapping("/stats")
public class CompetitionController implements CompetitionEndpoint {

    private static final Logger AUDIT_LOGGER = LogManager.getLogger(LoggerName.AUDIT.get());

    private final FoldingRepository foldingRepository;
    private final StatsRepository statsRepository;
    private final UserStatsParser userStatsParser;
    private final UserStatsResetter userStatsResetter;

    /**
     * {@link Autowired} constructor.
     *
     * @param foldingRepository the {@link FoldingRepository}
     * @param statsRepository   the {@link StatsRepository}
     * @param userStatsParser   the {@link UserStatsParser}
     * @param userStatsResetter the {@link UserStatsResetter}
     */
    @Autowired
    public CompetitionController(final FoldingRepository foldingRepository,
        final StatsRepository statsRepository,
        final UserStatsParser userStatsParser,
        final UserStatsResetter userStatsResetter) {
        this.foldingRepository = foldingRepository;
        this.statsRepository = statsRepository;
        this.userStatsParser = userStatsParser;
        this.userStatsResetter = userStatsResetter;
    }

    @Override
    @WriteRequired
    @RolesAllowed("admin")
    @PatchMapping(path = "/users/{userId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> updateUserWithOffset(@PathVariable("userId") final int userId,
        @RequestBody final OffsetTcStatsRequest offsetTcStatsRequest,
        final HttpServletRequest request) {
        AUDIT_LOGGER.info("PATCH request to offset user stats received at '{}' with request {}", request.getRequestURI(), offsetTcStatsRequest);

        final User user = foldingRepository.getUserWithPasskey(userId);
        final Hardware hardware = user.hardware();
        final OffsetTcStats offsetTcStats = OffsetTcStats.create(offsetTcStatsRequest);

        // TODO: What happens if both points and multipliedPoints are empty?
        final OffsetTcStats offsetTcStatsToPersist = OffsetTcStats.updateWithHardwareMultiplier(offsetTcStats, hardware.multiplier());

        final OffsetTcStats createdOffsetStats = statsRepository.createOrUpdateOffsetStats(user, offsetTcStatsToPersist);

        SystemStateManager.next(SystemState.UPDATING_STATS);
        userStatsParser.parseTcStatsForUser(user);
        SystemStateManager.next(SystemState.WRITE_EXECUTED);
        AUDIT_LOGGER.info("Updated user with ID {} with points offset: {}", userId, createdOffsetStats);
        return ok();
    }

    @Override
    @WriteRequired
    @RolesAllowed("admin")
    @PostMapping(path = "/manual/update")
    public ResponseEntity<Void> updateStats(final HttpServletRequest request) {
        AUDIT_LOGGER.info("GET request received to manually update TC stats at '{}?{}", request.getRequestURI(), extractParameters(request));
        final Collection<User> users = foldingRepository.getAllUsersWithPasskeys();
        userStatsParser.parseTcStatsForUsers(users);
        return ok();
    }

    @Override
    @WriteRequired
    @RolesAllowed("admin")
    @PostMapping(path = "/manual/reset")
    public ResponseEntity<Void> resetStats() {
        AUDIT_LOGGER.info("GET request received to manually reset TC stats");

        SystemStateManager.next(SystemState.RESETTING_STATS);
        userStatsResetter.resetTeamCompetitionStatsForStartOfMonth();
        SystemStateManager.next(SystemState.WRITE_EXECUTED);
        return ok();
    }
}
