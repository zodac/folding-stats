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

import static net.zodac.folding.bean.tc.validation.UserValidatorTestData.DUMMY_PASSKEY;
import static net.zodac.folding.bean.tc.validation.UserValidatorTestData.VALID_LIVE_STATS_LINK;
import static net.zodac.folding.bean.tc.validation.UserValidatorTestData.VALID_PROFILE_LINK;
import static net.zodac.folding.bean.tc.validation.UserValidatorTestData.generateHardware;
import static net.zodac.folding.bean.tc.validation.UserValidatorTestData.generateTeam;
import static net.zodac.folding.bean.tc.validation.UserValidatorTestData.nextUserId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import net.zodac.folding.api.exception.ValidationException;
import net.zodac.folding.api.tc.Category;
import net.zodac.folding.api.tc.Role;
import net.zodac.folding.api.tc.Team;
import net.zodac.folding.api.tc.User;
import net.zodac.folding.bean.api.FoldingRepository;
import net.zodac.folding.bean.tc.validation.retriever.ValidFoldingStatsRetriever;
import net.zodac.folding.hardware.Hardware;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for validating the delete of a user with {@link UserValidator}.
 */
class UserValidatorDeleteTest {

    @Test
    void whenValidatingDelete_andUserIsNotCaptain_thenSuccessResponseIsReturned() {
        final Hardware hardware = generateHardware();
        final Team team = generateTeam();

        final User userToDelete = User.create(
            nextUserId(),
            "user",
            "user",
            DUMMY_PASSKEY,
            Category.NVIDIA_GPU,
            VALID_PROFILE_LINK,
            VALID_LIVE_STATS_LINK,
            hardware,
            team,
            Role.MEMBER
        );

        final FoldingRepository foldingRepository = new MockFoldingRepository();

        final UserValidator userValidator = new UserValidator(foldingRepository, new ValidFoldingStatsRetriever());
        final User response = userValidator.delete(userToDelete);

        assertThat(response)
            .as("Expected validation to pass")
            .isNotNull();
    }

    @Test
    void whenValidatingDelete_andUserIsCaptain_thenFailureResponseIsReturned() {
        final Hardware hardware = generateHardware();
        final Team team = generateTeam();

        final User userToDelete = User.create(
            nextUserId(),
            "user",
            "user",
            DUMMY_PASSKEY,
            Category.NVIDIA_GPU,
            VALID_PROFILE_LINK,
            VALID_LIVE_STATS_LINK,
            hardware,
            team,
            Role.CAPTAIN
        );

        final FoldingRepository foldingRepository = new MockFoldingRepository();

        final UserValidator userValidator = new UserValidator(foldingRepository, new ValidFoldingStatsRetriever());
        final ValidationException e = catchThrowableOfType(ValidationException.class, () -> userValidator.delete(userToDelete));
        assertThat(e.getValidationFailure().errors())
            .containsOnly(String.format("Cannot delete user '%s' since they are team captain", userToDelete.displayName()));
    }
}
