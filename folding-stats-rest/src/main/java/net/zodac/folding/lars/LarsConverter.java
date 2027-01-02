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

package net.zodac.folding.lars;

import java.util.Collection;
import java.util.List;
import net.zodac.folding.api.tc.Hardware;
import net.zodac.folding.api.tc.HardwareMake;
import net.zodac.folding.api.tc.HardwareType;
import net.zodac.folding.api.tc.lars.LarsGpu;
import net.zodac.folding.api.tc.lars.LarsGpuResponse;
import net.zodac.folding.api.util.LoggerName;
import net.zodac.folding.api.util.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Converts the format of the LARS PPD database to {@link Hardware}.
 */
public final class LarsConverter {

    private static final Logger LARS_LOGGER = LogManager.getLogger(LoggerName.LARS.get());

    private LarsConverter() {

    }

    /**
     * Converts a {@link LarsGpuResponse} to {@link Hardware}. Any {@link LarsGpu} with a missing or invalid value is ignored.
     *
     * @param larsGpuResponse the {@link LarsGpuResponse} to convert
     * @return the valid {@link Hardware}
     */
    public static Collection<Hardware> toHardware(final LarsGpuResponse larsGpuResponse) {
        final Collection<LarsGpu> rankedGpus = larsGpuResponse.rankedGpus();
        if (rankedGpus == null) {
            return List.of();
        }

        return rankedGpus
            .stream()
            .filter(LarsConverter::isValid)
            .map(LarsConverter::convertGpu)
            .distinct()
            .toList();
    }

    private static boolean isValid(final LarsGpu larsGpu) {
        if (hasValidDescription(larsGpu) && hasValidPerformance(larsGpu)) {
            return true;
        }

        LARS_LOGGER.warn("Invalid {}: {}", LarsGpu.class.getSimpleName(), larsGpu);
        return false;
    }

    private static boolean hasValidDescription(final LarsGpu larsGpu) {
        return StringUtils.isNotBlank(larsGpu.detailedName())
            && StringUtils.isNotBlank(larsGpu.name())
            && HardwareMake.get(larsGpu.make()) != HardwareMake.INVALID;
    }

    private static boolean hasValidPerformance(final LarsGpu larsGpu) {
        return larsGpu.multiplier() > 0.0d && larsGpu.ppdAverageOverall() > 0L;
    }

    private static Hardware convertGpu(final LarsGpu larsGpu) {
        return Hardware.create(
            Hardware.EMPTY_HARDWARE_ID,
            larsGpu.detailedName(),
            larsGpu.name(),
            HardwareMake.get(larsGpu.make()),
            HardwareType.GPU,
            larsGpu.multiplier(),
            larsGpu.ppdAverageOverall()
        );
    }
}
