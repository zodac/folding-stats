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

package net.zodac.folding.bean.tc.ppd;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Proxy;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.zodac.folding.api.tc.Hardware;
import net.zodac.folding.api.tc.HardwareMake;
import net.zodac.folding.api.tc.HardwareType;
import net.zodac.folding.api.tc.ppd.PpdData;
import net.zodac.folding.api.tc.ppd.PpdUpdateResult;
import net.zodac.folding.bean.api.FoldingRepository;
import net.zodac.folding.db.postgres.DatabaseConnectionException;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link PpdHardwareUpdater}.
 */
class PpdHardwareUpdaterTest {

    private static final String READ_METHOD = "getAllHardware";

    private static final Hardware EXISTING_SAME = create(1, "same", HardwareType.GPU, 100L);
    private static final Hardware EXISTING_CHANGED = create(2, "changed", HardwareType.GPU, 100L);
    private static final Hardware EXISTING_GPU = create(3, "gpu", HardwareType.GPU, 100L);
    private static final Hardware EXISTING_CPU = create(4, "cpu", HardwareType.CPU, 100L);
    private static final List<Hardware> EXISTING = List.of(EXISTING_SAME, EXISTING_CHANGED, EXISTING_GPU, EXISTING_CPU);

    private static final Hardware NEW = create(Hardware.EMPTY_HARDWARE_ID, "new", HardwareType.GPU, 100L);
    private static final Collection<Hardware> FROM_SOURCE = List.of(
        create(Hardware.EMPTY_HARDWARE_ID, "same", HardwareType.GPU, 100L),
        create(Hardware.EMPTY_HARDWARE_ID, "changed", HardwareType.GPU, 200L),
        NEW
    );

    private final Collection<String> calls = new ArrayList<>();

    @Test
    void whenUpdating_givenPartialSource_thenNothingIsDeleted() {
        final PpdUpdateResult result = createUpdater(false).update(PpdData.createPartial("test", FROM_SOURCE));

        assertThat(result)
            .isEqualTo(new PpdUpdateResult(1, 1, 0, 1));
        assertThat(calls)
            .containsExactly("updateHardware 2 changed 200", "createHardware 0 new 100");
    }

    @Test
    void whenUpdating_givenSourceWithAllGpus_thenOnlyMissingGpuIsDeleted_andCpuIsKept() {
        final PpdUpdateResult result = createUpdater(false).update(PpdData.createComplete("test", FROM_SOURCE, HardwareType.GPU));

        assertThat(result)
            .isEqualTo(new PpdUpdateResult(1, 1, 1, 1));
        assertThat(calls)
            .containsExactly("deleteHardware 3 gpu 100", "updateHardware 2 changed 200", "createHardware 0 new 100");
    }

    @Test
    void whenUpdating_givenDatabaseErrors_thenAllHardwareIsStillAttempted_andNoneIsCounted() {
        final PpdUpdateResult result = createUpdater(true).update(PpdData.createComplete("test", FROM_SOURCE, HardwareType.GPU));

        assertThat(result)
            .isEqualTo(new PpdUpdateResult(0, 0, 0, 3));
        assertThat(calls)
            .hasSize(3);
    }

    // Records each call that changes some hardware, and optionally fails it
    private PpdHardwareUpdater createUpdater(final boolean failing) {
        final ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        return new PpdHardwareUpdater((FoldingRepository) Proxy.newProxyInstance(classLoader, new Class<?>[] {FoldingRepository.class},
            (_, method, args) -> {
                if (READ_METHOD.equals(method.getName())) {
                    return EXISTING;
                }

                final Hardware hardware = (Hardware) args[0];
                calls.add(String.format("%s %s %s %s", method.getName(), hardware.id(), hardware.hardwareName(), hardware.averagePpd()));
                if (failing) {
                    throw new DatabaseConnectionException("error", new SQLException());
                }
                return method.getReturnType() == void.class ? null : hardware;
            }));
    }

    private static Hardware create(final int id, final String name, final HardwareType hardwareType, final long averagePpd) {
        return Hardware.create(id, name, name, HardwareMake.NVIDIA, hardwareType, 1.50d, averagePpd);
    }
}
