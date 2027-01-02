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

import static net.zodac.folding.test.integration.util.DummyAuthenticationData.INVALID_USERNAME;
import static net.zodac.folding.test.integration.util.DummyAuthenticationData.READ_ONLY_USER;
import static net.zodac.folding.test.integration.util.rest.request.HardwareUtils.HARDWARE_REQUEST_SENDER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.net.HttpURLConnection;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.zodac.folding.client.java.response.HardwareResponseParser;
import net.zodac.folding.hardware.Hardware;
import net.zodac.folding.hardware.HardwareMake;
import net.zodac.folding.hardware.ppd.LarsGpu;
import net.zodac.folding.hardware.ppd.LarsGpuResponse;
import net.zodac.folding.hardware.ppd.PpdUpdateResult;
import net.zodac.folding.rest.api.exception.FoldingRestException;
import net.zodac.folding.rest.api.util.RestUtilConstants;
import net.zodac.folding.test.integration.util.SystemCleaner;
import net.zodac.folding.test.integration.util.rest.request.HardwareImportUtils;
import net.zodac.folding.test.integration.util.rest.request.LarsUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for the updated of all {@link Hardware} from the LARS DB.
 */
class LarsTest {

    private static final String CPU_FILE = """
        [{"hardwareName": "CPU #1", "displayName": "CPU1", "hardwareMake": "AMD", "hardwareType": "CPU", "multiplier": 1.5, "averagePpd": 100}]
        """;

    @BeforeEach
    void setUp() throws FoldingRestException {
        SystemCleaner.cleanSystemForSimpleTests();
        LarsUtils.deleteAllGpusFromLarsDb();
    }

    @AfterEach
    void tearDown() throws FoldingRestException {
        setUp();
    }

    @Test
    void whenUpdatingHardwareFromLars_givenLarsHasNoHardware_thenSystemIsNotUpdated() throws FoldingRestException {
        LarsUtils.manualLarsUpdate();

        final Collection<Hardware> allHardwareAfterUpdate = HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll());
        assertThat(allHardwareAfterUpdate)
            .as("Expected no hardware to have been added to the system")
            .isEmpty();
    }

    @Test
    void whenUpdatingHardwareFromLars_givenSystemHasNoHardware_thenSystemIsUpdatedWithLarsHardware() throws FoldingRestException {
        final Collection<Hardware> allHardwareBeforeUpdate = HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll());
        assertThat(allHardwareBeforeUpdate)
            .as("Expected there to be no hardware in the system when starting the test")
            .isEmpty();

        LarsUtils.addGpusToLarsDb(
            create("Hardware1", HardwareMake.NVIDIA, "Hardware #1", 1, 1_000L, 1.00d)
        );

        LarsUtils.manualLarsUpdate();

        final Collection<Hardware> allHardwareAfterUpdate = HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll());
        assertThat(allHardwareAfterUpdate)
            .as("Expected one hardware to have been added to the system")
            .hasSize(1);
    }

    @Test
    void whenUpdatingHardwareFromLars_givenLarsHasNoNewHardware_thenSystemIsNotUpdated() throws FoldingRestException {
        LarsUtils.addGpusToLarsDb(
            create("Hardware1", HardwareMake.NVIDIA, "Hardware #1", 1, 1_000L, 1.00d)
        );

        LarsUtils.manualLarsUpdate();

        final Collection<Hardware> allHardwareAfterFirstUpdate = HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll());
        assertThat(allHardwareAfterFirstUpdate)
            .as("Expected one hardware to have been added to the system after first update")
            .hasSize(1);

        LarsUtils.manualLarsUpdate();

        final Collection<Hardware> allHardwareAfterSecondUpdate = HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll());
        assertThat(allHardwareAfterSecondUpdate)
            .as("Expected no additional hardware to have been added to the system after second update")
            .hasSize(1);
    }

    @Test
    void whenUpdatingHardwareFromLars_givenLarsHasChangesToExistingHardware_thenExistingHardwareIsUpdated() throws FoldingRestException {
        LarsUtils.addGpusToLarsDb(
            create("Hardware1", HardwareMake.NVIDIA, "Hardware #1", 1, 1_000L, 1.00d)
        );

        LarsUtils.manualLarsUpdate();

        final Collection<Hardware> allHardwareAfterFirstUpdate = HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll());
        assertThat(allHardwareAfterFirstUpdate)
            .as("Expected one hardware to have been added to the system after first update")
            .hasSize(1);

        final Hardware hardwareAfterFirstUpdate = allHardwareAfterFirstUpdate.iterator().next();
        assertThat(hardwareAfterFirstUpdate)
            .as("Expected first hardware to match contents of provided LARS GPU")
            .extracting("hardwareName", "hardwareMake", "averagePpd")
            .containsExactly("Hardware #1", HardwareMake.NVIDIA, 1_000L);

        LarsUtils.addGpusToLarsDb(
            create("Hardware1", HardwareMake.AMD, "Hardware #1", 1, 1_500L, 1.00d)
        );
        LarsUtils.manualLarsUpdate();

        final Collection<Hardware> allHardwareAfterSecondUpdate = HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll());
        assertThat(allHardwareAfterSecondUpdate)
            .as("Expected no additional hardware to have been added to the system after second update")
            .hasSize(1);

        final Hardware hardwareAfterSecondUpdate = allHardwareAfterSecondUpdate.iterator().next();
        assertThat(hardwareAfterSecondUpdate)
            .as("Expected first hardware to be updated match contents of updated LARS GPU")
            .extracting("hardwareName", "hardwareMake", "averagePpd")
            .containsExactly("Hardware #1", HardwareMake.AMD, 1_500L);
    }

    @Test
    void whenUpdatingHardwareFromLars_givenLarsHasRemovedSomeExistingHardware_thenThatExistingHardwareIsDeleted() throws FoldingRestException {
        LarsUtils.addGpusToLarsDb(
            create("Hardware1", HardwareMake.NVIDIA, "Hardware #1", 1, 1_000L, 1.00d),
            create("Hardware2", HardwareMake.NVIDIA, "Hardware #2", 2, 900L, 1.11d)
        );

        LarsUtils.manualLarsUpdate();

        final Collection<Hardware> allHardwareAfterFirstUpdate = HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll());
        assertThat(allHardwareAfterFirstUpdate)
            .as("Expected two hardwares to have been added to the system after first update")
            .hasSize(2);

        LarsUtils.deleteAllGpusFromLarsDb();
        LarsUtils.addGpusToLarsDb(
            create("Hardware1", HardwareMake.NVIDIA, "Hardware #1", 1, 1_000L, 1.00d)
        );
        LarsUtils.manualLarsUpdate();

        final Collection<Hardware> allHardwareAfterSecondUpdate = HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll());
        assertThat(allHardwareAfterFirstUpdate)
            .as("Expected one hardware to have been deleted from the system after second update")
            .hasSize(2);

        final Hardware hardwareAfterSecondUpdate = allHardwareAfterSecondUpdate.iterator().next();
        assertThat(hardwareAfterSecondUpdate.hardwareName())
            .as("Expected second hardware to have been deleted from the system")
            .isNotEqualTo("Hardware #2");
    }

    @Test
    void whenUpdatingHardwareFromLars_givenLarsHasAddedSomeNewHardware_thenNewHardwareIsCreated() throws FoldingRestException {
        final Collection<Hardware> initialHardware = HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll());
        final int numberOfInitialHardware = initialHardware.size();

        LarsUtils.addGpusToLarsDb(
            create("Hardware1", HardwareMake.NVIDIA, "Hardware #1", 1, 1_000L, 1.00d),
            create("Hardware2", HardwareMake.NVIDIA, "Hardware #2", 2, 900L, 1.11d)
        );

        LarsUtils.manualLarsUpdate();

        final Collection<Hardware> allHardwareAfterFirstUpdate = HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll());
        assertThat(allHardwareAfterFirstUpdate)
            .as("Expected two hardwares to have been added to the system after first update")
            .hasSize(numberOfInitialHardware + 2);

        LarsUtils.addGpusToLarsDb(
            create("Hardware3", HardwareMake.AMD, "Hardware #3", 3, 750L, 1.33d)
        );
        LarsUtils.manualLarsUpdate();

        final Collection<Hardware> allHardwareAfterSecondUpdate = HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll());
        assertThat(allHardwareAfterSecondUpdate)
            .as("Expected one more hardware to have been added to the system after second update")
            .hasSize(allHardwareAfterFirstUpdate.size() + 1);
    }

    @Test
    void whenUpdatingHardwareFromLars_givenNewLarsEntryHasNoPpd_thenNewHardwareIsIgnored() throws FoldingRestException {
        LarsUtils.addGpusToLarsDb(
            create("Hardware1", HardwareMake.NVIDIA, "Hardware #1", 1, 1_000L, 1.00d),
            create("Hardware2", HardwareMake.NVIDIA, "Hardware #2", 2, 900L, 1.11d)
        );

        LarsUtils.manualLarsUpdate();

        final Collection<Hardware> allHardwareAfterFirstUpdate = HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll());
        assertThat(allHardwareAfterFirstUpdate)
            .as("Expected two hardwares to have been added to the system after first update")
            .hasSize(2);

        LarsUtils.addGpusToLarsDb(
            create("Hardware3", HardwareMake.NVIDIA, "Hardware #3", 3, 0L, 0.00d)
        );
        LarsUtils.manualLarsUpdate();

        final Collection<Hardware> allHardwareAfterSecondUpdate = HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll());
        assertThat(allHardwareAfterSecondUpdate)
            .as("Expected no hardware to have been added to the system after second update")
            .hasSize(2);
    }

    @Test
    void whenUpdatingHardwareFromLars_givenBestHardwareHasNewPpdValue_thenAllOtherHardwareMultipliersAreUpdated() throws FoldingRestException {
        LarsUtils.addGpusToLarsDb(
            create("Hardware1", HardwareMake.NVIDIA, "Hardware #1", 1, 10_000L, 1.00d),
            create("Hardware2", HardwareMake.NVIDIA, "Hardware #2", 2, 5_000L, 2.00d),
            create("Hardware3", HardwareMake.NVIDIA, "Hardware #3", 3, 1_000L, 10.00d)
        );

        LarsUtils.manualLarsUpdate();

        final List<Hardware> allHardwareAfterFirstUpdate = new ArrayList<>(HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll()));
        assertThat(allHardwareAfterFirstUpdate)
            .as("Expected three hardwares to have been added to the system after first update")
            .hasSize(3);

        assertThat(allHardwareAfterFirstUpdate.getFirst())
            .as("Expected first hardware to have correct multiplier after first update: %s", allHardwareAfterFirstUpdate)
            .extracting("hardwareName", "multiplier")
            .containsExactly("Hardware #1", 1.0d);
        assertThat(allHardwareAfterFirstUpdate.get(1))
            .as("Expected second hardware to have correct multiplier after first update: %s", allHardwareAfterFirstUpdate)
            .extracting("hardwareName", "multiplier")
            .containsExactly("Hardware #2", 2.0d);
        assertThat(allHardwareAfterFirstUpdate.get(2))
            .as("Expected third hardware to have correct multiplier after first update: %s", allHardwareAfterFirstUpdate)
            .extracting("hardwareName", "multiplier")
            .containsExactly("Hardware #3", 10.0d);

        LarsUtils.deleteAllGpusFromLarsDb();
        LarsUtils.addGpusToLarsDb(
            create("Hardware1", HardwareMake.NVIDIA, "Hardware #1", 1, 20_000L, 1.00d),
            create("Hardware2", HardwareMake.NVIDIA, "Hardware #2", 2, 5_000L, 4.00d),
            create("Hardware3", HardwareMake.NVIDIA, "Hardware #3", 3, 1_000L, 20.00d)
        );
        LarsUtils.manualLarsUpdate();

        final List<Hardware> allHardwareAfterSecondUpdate = new ArrayList<>(HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll()));
        assertThat(allHardwareAfterSecondUpdate)
            .as("Expected no hardware to have been added to the system after second update")
            .hasSize(3);

        assertThat(allHardwareAfterSecondUpdate.getFirst())
            .as("Expected first hardware to have an unchanged multiplier after second update")
            .extracting("hardwareName", "multiplier")
            .containsExactly("Hardware #1", 1.0d);
        assertThat(allHardwareAfterSecondUpdate.get(1))
            .as("Expected second hardware to have an updated multiplier after second update")
            .extracting("hardwareName", "multiplier")
            .containsExactly("Hardware #2", 4.0d);
        assertThat(allHardwareAfterSecondUpdate.get(2))
            .as("Expected third hardware to have an updated multiplier after second update")
            .extracting("hardwareName", "multiplier")
            .containsExactly("Hardware #3", 20.0d);
    }

    @Test
    void whenUpdatingHardwareFromLars_givenCpuInSystem_thenCpuIsNotDeleted() throws FoldingRestException {
        HardwareImportUtils.importHardware(CPU_FILE);
        LarsUtils.addGpusToLarsDb(
            create("Hardware1", HardwareMake.NVIDIA, "Hardware #1", 1, 1_000L, 1.00d)
        );

        LarsUtils.manualLarsUpdate();

        assertThat(HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll()))
            .as("Expected the CPU to be kept, as LARS only has GPUs")
            .extracting(Hardware::hardwareName)
            .containsExactlyInAnyOrder("CPU #1", "Hardware #1");
    }

    @Test
    void whenImportingHardware_givenFileInLarsFormat_thenHardwareIsUpdatedAndCreated_andNoneIsDeleted() throws FoldingRestException {
        LarsUtils.addGpusToLarsDb(
            create("Hardware1", HardwareMake.NVIDIA, "Hardware #1", 1, 1_000L, 1.00d),
            create("Hardware2", HardwareMake.NVIDIA, "Hardware #2", 2, 500L, 2.00d)
        );
        LarsUtils.manualLarsUpdate();

        final LarsGpuResponse larsGpuResponse = new LarsGpuResponse(List.of(
            create("Hardware2", HardwareMake.NVIDIA, "Hardware #2", 2, 250L, 4.00d),
            create("Hardware3", HardwareMake.AMD, "Hardware #3", 3, 100L, 10.00d)
        ));
        final HttpResponse<String> response =
            HardwareImportUtils.importHardware(RestUtilConstants.JSON_MAPPER.writeValueAsString(larsGpuResponse));

        assertThat(response.statusCode())
            .as("Expected a 200_OK: %s", response.body())
            .isEqualTo(HttpURLConnection.HTTP_OK);
        assertThat(RestUtilConstants.JSON_MAPPER.readValue(response.body(), PpdUpdateResult.class))
            .isEqualTo(new PpdUpdateResult(1, 1, 0, 0));
        assertThat(HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll()))
            .extracting(Hardware::hardwareName, Hardware::multiplier)
            .containsExactlyInAnyOrder(tuple("Hardware #1", 1.00d), tuple("Hardware #2", 4.00d), tuple("Hardware #3", 10.00d));
    }

    @Test
    void whenImportingHardware_givenInvalidFile_thenRequestFails_andSystemIsNotUpdated() throws FoldingRestException {
        for (final String invalidFile : List.of("not JSON", "[]", CPU_FILE.replace("1.5", "0.5"))) {
            assertThat(HardwareImportUtils.importHardware(invalidFile).statusCode())
                .as("Expected a 400_BAD_REQUEST for: %s", invalidFile)
                .isEqualTo(HttpURLConnection.HTTP_BAD_REQUEST);
        }

        assertThat(HardwareResponseParser.getAll(HARDWARE_REQUEST_SENDER.getAll()))
            .isEmpty();
    }

    @Test
    void whenImportingHardware_givenNoCredentials_orReadOnlyUser_thenRequestIsRefused() throws FoldingRestException {
        assertThat(HardwareImportUtils.importHardware(CPU_FILE, INVALID_USERNAME.userName(), INVALID_USERNAME.password()).statusCode())
            .isEqualTo(HttpURLConnection.HTTP_UNAUTHORIZED);
        assertThat(HardwareImportUtils.importHardware(CPU_FILE, READ_ONLY_USER.userName(), READ_ONLY_USER.password()).statusCode())
            .isEqualTo(HttpURLConnection.HTTP_FORBIDDEN);
    }

    private static LarsGpu create(final String displayName,
        final HardwareMake hardwareMake,
        final String modelInfo,
        final int rank,
        final long averagePpd,
        final double multiplier) {
        return new LarsGpu(
            displayName,
            modelInfo,
            hardwareMake.name(),
            rank,
            multiplier,
            averagePpd
        );
    }
}
