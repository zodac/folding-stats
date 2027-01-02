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

package net.zodac.folding.ppd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import net.zodac.folding.api.exception.InvalidPpdDataException;
import net.zodac.folding.api.exception.ValidationException;
import net.zodac.folding.api.tc.Hardware;
import net.zodac.folding.api.tc.HardwareMake;
import net.zodac.folding.api.tc.HardwareType;
import net.zodac.folding.api.tc.ppd.PpdData;
import net.zodac.folding.rest.api.util.RestUtilConstants;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link PpdFileParser}.
 */
class PpdFileParserTest {

    private static final Hardware GPU =
        Hardware.create(Hardware.EMPTY_HARDWARE_ID, "GA102 [RTX 3080]", "RTX 3080", HardwareMake.NVIDIA, HardwareType.GPU, 1.50d, 100L);

    @Test
    void whenParsing_givenLarsResponse_andHardwareList_thenBothGiveTheSameData() {
        final PpdData fromLarsFormat = PpdFileParser.parse("""
            {
                "api_name": "Folding@Home GPU PPD Rank List",
                "folding_at_home_gpu_ppd_rank_list": [
                    {
                        "gpu_rank": 1,
                        "gpu_handicap": 1.5,
                        "gpu_name": "RTX 3080",
                        "make": "Nvidia",
                        "fah_client_description": "GA102 [RTX 3080]",
                        "ppd_average_overall": 100
                    },
                    {
                        "gpu_name": "No PPD",
                        "make": "Nvidia",
                        "fah_client_description": "No PPD"
                    }
                ]
            }
            """);
        final PpdData fromHardwareList = PpdFileParser.parse("""
            [
                {
                    "hardwareName": "GA102 [RTX 3080]",
                    "displayName": "RTX 3080",
                    "hardwareMake": "NVIDIA",
                    "hardwareType": "GPU",
                    "multiplier": 1.5,
                    "averagePpd": 100
                }
            ]
            """);

        assertThat(fromLarsFormat)
            .isEqualTo(fromHardwareList)
            .isEqualTo(PpdData.createPartial("file", List.of(GPU)));
        assertThat(fromLarsFormat.completeTypes())
            .as("Expected nothing to be deleted because of a file")
            .isEmpty();
    }

    @Test
    void whenParsing_givenHardwareReturnedByTheSystem_thenItCanBeImportedAgain() {
        final Hardware cpu = Hardware.create(7, "Ryzen 9", "Ryzen 9", HardwareMake.AMD, HardwareType.CPU, 1.00d, 50L);

        final PpdData result = PpdFileParser.parse(RestUtilConstants.JSON_MAPPER.writeValueAsString(List.of(cpu)));

        assertThat(result.hardware())
            .containsExactly(Hardware.updateWithId(Hardware.EMPTY_HARDWARE_ID, cpu));
    }

    @Test
    void whenParsing_givenListWithInvalidHardware_thenWholeFileIsRejected() {
        assertThatThrownBy(() -> PpdFileParser.parse("""
            [
                {"hardwareName": "a", "displayName": "a", "hardwareMake": "NVIDIA", "hardwareType": "GPU", "multiplier": 1.5, "averagePpd": 100},
                {"hardwareName": "b", "displayName": "b", "hardwareMake": "NVIDIA", "hardwareType": "GPU", "multiplier": 0.5, "averagePpd": 100}
            ]
            """))
            .isInstanceOf(ValidationException.class);
    }

    @Test
    void whenParsing_givenNoHardware_thenExceptionIsThrown() {
        for (final String json : List.of("[]", "{}", "{\"folding_at_home_gpu_ppd_rank_list\": []}")) {
            assertThatThrownBy(() -> PpdFileParser.parse(json))
                .as("Expected file to be rejected: %s", json)
                .isInstanceOf(InvalidPpdDataException.class)
                .hasMessage("No valid hardware found in the file");
        }
    }

    @Test
    void whenParsing_givenInvalidJson_thenExceptionIsThrown() {
        for (final String json : List.of("<html>Just a moment...</html>", "[1]", "{\"folding_at_home_gpu_ppd_rank_list\": 1}")) {
            assertThatThrownBy(() -> PpdFileParser.parse(json))
                .as("Expected file to be rejected: %s", json)
                .isInstanceOf(InvalidPpdDataException.class)
                .hasMessageContaining("not valid JSON");
        }
    }
}
