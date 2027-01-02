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

package net.zodac.folding.bean.tc.user;

import java.util.Collection;
import net.zodac.folding.api.tc.User;
import net.zodac.folding.bean.StatsRepository;
import net.zodac.folding.bean.api.FoldingRepository;
import net.zodac.folding.db.postgres.DatabaseConnectionException;
import net.zodac.folding.state.StatsLock;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Resets the stats for the {@code Team Competition}.
 */
@Component
public class UserStatsResetter {

    private static final Logger LOGGER = LogManager.getLogger();

    private final FoldingRepository foldingRepository;
    private final StatsRepository statsRepository;
    private final UserStatsParser userStatsParser;

    /**
     * {@link Autowired} constructor.
     *
     * @param foldingRepository the {@link FoldingRepository}
     * @param statsRepository   the {@link StatsRepository}
     * @param userStatsParser   the {@link UserStatsParser}
     */
    @Autowired
    public UserStatsResetter(final FoldingRepository foldingRepository,
        final StatsRepository statsRepository,
        final UserStatsParser userStatsParser) {
        this.foldingRepository = foldingRepository;
        this.statsRepository = statsRepository;
        this.userStatsParser = userStatsParser;
    }

    /**
     * Resets the {@code Team Competition} stats for all {@link User}s, at the end of a month.
     *
     * <p>
     * The next month's competition does not start yet, so we don't pull the latest stats. The initial stats are set by
     * {@link #resetTeamCompetitionStatsForStartOfMonth()}.
     *
     * @see StatsRepository#resetAllTeamCompetitionUserStats()
     */
    public void resetTeamCompetitionStatsForEndOfMonth() {
        try {
            LOGGER.info("Resetting Team Competition stats");
            StatsLock.runExclusively(statsRepository::resetAllTeamCompetitionUserStats);
        } catch (final DatabaseConnectionException e) {
            LOGGER.warn("Error manually resetting TC stats", e);
        } catch (final Exception e) {
            LOGGER.warn("Unexpected error manually resetting TC stats", e);
        }
    }

    /**
     * Resets the {@code Team Competition} stats for all {@link User}s, for the start of a new month.
     *
     * <p>
     * When we're starting a new month, we'll also pull the latest stats for all {@link User}s for their initial stats for the month. If that
     * fails for a {@link User}, the next successful stats update will set them.
     *
     * @see StatsRepository#resetAllTeamCompetitionUserStats()
     * @see UserStatsParser#parseTcStatsForUsers(Iterable)
     */
    public void resetTeamCompetitionStatsForStartOfMonth() {
        try {
            LOGGER.info("Resetting Team Competition stats for start of a new month");
            StatsLock.runExclusively(() -> {
                statsRepository.resetAllTeamCompetitionUserStats();

                final Collection<User> users = foldingRepository.getAllUsersWithPasskeys();
                userStatsParser.parseTcStatsForUsers(users);
            });
        } catch (final DatabaseConnectionException e) {
            LOGGER.warn("Error manually resetting TC stats for new month", e);
        } catch (final Exception e) {
            LOGGER.warn("Unexpected error manually resetting TC stats for new month", e);
        }
    }
}
