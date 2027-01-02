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

package net.zodac.folding.bean.tc.lars;

import net.zodac.folding.api.tc.Hardware;
import net.zodac.folding.api.tc.lars.LarsRetriever;
import net.zodac.folding.api.tc.ppd.PpdData;
import net.zodac.folding.api.util.EnvironmentVariableUtils;
import net.zodac.folding.api.util.LoggerName;
import net.zodac.folding.bean.tc.ppd.PpdHardwareUpdater;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Retrieves the latest {@link PpdData} from LARS, then updates the {@link Hardware} in the system with it.
 */
@Component
public class LarsHardwareUpdater {

    private static final Logger LARS_LOGGER = LogManager.getLogger(LoggerName.LARS.get());
    private static final String LARS_URL_ROOT = EnvironmentVariableUtils.getOrDefault("LARS_URL_ROOT", "https://folding.lar.systems");

    private final LarsRetriever larsRetriever;
    private final PpdHardwareUpdater ppdHardwareUpdater;

    /**
     * {@link Autowired} constructor.
     *
     * @param larsRetriever      the {@link LarsRetriever}
     * @param ppdHardwareUpdater the {@link PpdHardwareUpdater}
     */
    @Autowired
    public LarsHardwareUpdater(final LarsRetriever larsRetriever, final PpdHardwareUpdater ppdHardwareUpdater) {
        this.larsRetriever = larsRetriever;
        this.ppdHardwareUpdater = ppdHardwareUpdater;
    }

    /**
     * Retrieves the GPUs from LARS, then updates the system. Nothing is changed if LARS is not available.
     *
     * <p>
     * Each {@link Hardware} requires a {@code multiplier}, which is calculated by the LARS PPD DB itself. The formula for the {@code multiplier} is:
     * <pre>
     *     (PPD of best {@link Hardware}) / (PPD of current {@link Hardware})
     * </pre>
     *
     * @see PpdHardwareUpdater#update(PpdData)
     */
    public void retrieveHardwareAndPersist() {
        try {
            final PpdData larsGpus = larsRetriever.retrieveGpus(LARS_URL_ROOT + "/api/gpu_ppd/gpu_rank_list.json");
            if (larsGpus.hardware().isEmpty()) {
                LARS_LOGGER.warn("No GPUs retrieved from LARS DB");
                return;
            }

            ppdHardwareUpdater.update(larsGpus);
            LARS_LOGGER.info("LARS update complete");
        } catch (final Exception e) {
            LARS_LOGGER.warn("Unexpected error updating LARS hardware data", e);
        }
    }
}
