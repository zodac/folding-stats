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

package net.zodac.folding.bean.tc.validation;

import net.zodac.folding.api.tc.Category;
import net.zodac.folding.api.tc.Team;
import net.zodac.folding.hardware.Hardware;
import net.zodac.folding.hardware.HardwareMake;
import net.zodac.folding.hardware.HardwareType;
import net.zodac.folding.rest.api.tc.request.UserRequest;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * Values and input for the tests of {@link UserValidator}.
 */
final class UserValidatorTestData {

    static final String DUMMY_PASSKEY = "DummyPasskey12345678901234567890";
    static final String VALID_PROFILE_LINK = "https://www.google.com";
    static final String VALID_LIVE_STATS_LINK = "https://www.google.ie";

    private static int hardwareId = 1;
    private static int teamId = 1;
    private static int userId = 1;

    private UserValidatorTestData() {

    }

    /**
     * Creates a {@link Hardware} with a unique ID.
     *
     * @return the {@link Hardware}
     */
    static Hardware generateHardware() {
        return Hardware.create(
            nextHardwareId(),
            "hardwareName",
            "displayName",
            HardwareMake.NVIDIA,
            HardwareType.GPU,
            1.00d,
            1L
        );
    }

    /**
     * Creates a {@link Team} with a unique ID.
     *
     * @return the {@link Team}
     */
    static Team generateTeam() {
        return Team.create(
            nextTeamId(),
            "teamName",
            "teamDescription",
            "https://www.google.com"
        );
    }

    /**
     * Creates a {@link UserRequest}, with a fixed display name.
     *
     * @param foldingUserName the Folding@Home username
     * @param passkey         the passkey
     * @param category        the {@link Category}
     * @param profileLink     the link to the profile of the user
     * @param liveStatsLink   the link to the live stats of the user
     * @param hardwareId      the ID of the {@link Hardware}
     * @param teamId          the ID of the {@link Team}
     * @param isCaptain       whether the user is the captain of the {@link Team}
     * @return the {@link UserRequest}
     */
    static UserRequest generateUserRequest(final String foldingUserName,
        final String passkey,
        final Category category,
        final @Nullable String profileLink,
        final @Nullable String liveStatsLink,
        final int hardwareId,
        final int teamId,
        final boolean isCaptain) {
        return new UserRequest(
            foldingUserName,
            "user",
            passkey,
            category.toString(),
            profileLink,
            liveStatsLink,
            hardwareId,
            teamId,
            isCaptain
        );
    }

    /**
     * Retrieves the next unused ID for a {@link Hardware}.
     *
     * @return the ID
     */
    static int nextHardwareId() {
        final int next = hardwareId;
        hardwareId++;
        return next;
    }

    /**
     * Retrieves the next unused ID for a {@link Team}.
     *
     * @return the ID
     */
    static int nextTeamId() {
        final int next = teamId;
        teamId++;
        return next;
    }

    /**
     * Retrieves the next unused ID for a user.
     *
     * @return the ID
     */
    static int nextUserId() {
        final int next = userId;
        userId++;
        return next;
    }
}
