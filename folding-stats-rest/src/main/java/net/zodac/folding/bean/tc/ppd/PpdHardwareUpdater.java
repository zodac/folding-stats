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

import static net.zodac.folding.api.util.NumberUtils.formatWithCommas;

import java.util.Collection;
import java.util.Map;
import net.zodac.folding.api.tc.Hardware;
import net.zodac.folding.api.tc.ppd.PpdData;
import net.zodac.folding.api.tc.ppd.PpdUpdateResult;
import net.zodac.folding.api.util.LoggerName;
import net.zodac.folding.bean.api.FoldingRepository;
import net.zodac.folding.db.postgres.DatabaseConnectionException;
import net.zodac.folding.ppd.HardwareSplitter;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Updates the {@link Hardware} in the system from {@link PpdData}, whichever source it came from.
 */
@Component
public class PpdHardwareUpdater {

    private static final Logger LARS_LOGGER = LogManager.getLogger(LoggerName.LARS.get());

    private final FoldingRepository foldingRepository;

    /**
     * {@link Autowired} constructor.
     *
     * @param foldingRepository the {@link FoldingRepository}
     */
    @Autowired
    public PpdHardwareUpdater(final FoldingRepository foldingRepository) {
        this.foldingRepository = foldingRepository;
    }

    /**
     * Updates the {@link Hardware} in the system.
     *
     * <p>
     * Depending on the state of the {@link Hardware}, one of the following will occur:
     * <ul>
     *     <li>
     *         If the {@link Hardware} is in the {@link PpdData} and does not exist in the DB, it will be <b>created</b>.
     *     </li>
     *     <li>
     *         If the {@link Hardware} exists in the DB but is not in the {@link PpdData}, it will be <b>deleted</b>. But only if the source has all
     *         {@link Hardware} of that type, as defined by {@link PpdData#completeTypes()}.
     *     </li>
     *     <li>
     *         If the {@link Hardware} is in both and either the {@code multiplier} or {@code averagePpd} is different, it will be <b>updated</b>.
     *     </li>
     *     <li>
     *         If the {@link Hardware} is in both and neither the {@code multiplier} nor {@code averagePpd} is different, it will be <b>ignored</b>.
     *     </li>
     * </ul>
     *
     * @param ppdData the {@link PpdData} to update from
     * @return the {@link PpdUpdateResult}
     */
    public PpdUpdateResult update(final PpdData ppdData) {
        LARS_LOGGER.debug("Updating hardware from {}", ppdData);
        final Collection<Hardware> fromSource = ppdData.hardware();
        final Collection<Hardware> existing = foldingRepository.getAllHardware();

        final int deleted = deleteAll(HardwareSplitter.toDelete(fromSource, getHardwareOfCompleteTypes(ppdData, existing)));
        final int updated = updateAll(HardwareSplitter.toUpdate(fromSource, existing));
        final int created = createAll(HardwareSplitter.toCreate(fromSource, existing));

        final PpdUpdateResult result = new PpdUpdateResult(created, updated, deleted, fromSource.size() - created - updated);
        LARS_LOGGER.info("Updated hardware from source '{}': {}", ppdData.source(), result);
        return result;
    }

    private static Collection<Hardware> getHardwareOfCompleteTypes(final PpdData ppdData, final Collection<Hardware> existing) {
        return existing
            .stream()
            .filter(hardware -> ppdData.completeTypes().contains(hardware.hardwareType()))
            .toList();
    }

    private int deleteAll(final Iterable<Hardware> toDelete) {
        int deleted = 0;
        for (final Hardware hardware : toDelete) {
            try {
                foldingRepository.deleteHardware(hardware);
                LARS_LOGGER.info("Deleted hardware '{}' (ID: {})", hardware.hardwareName(), hardware.id());
                deleted++;
            } catch (final DatabaseConnectionException e) {
                LARS_LOGGER.warn("Unexpected error deleting hardware {}", hardware, e);
            }
        }
        return deleted;
    }

    private int updateAll(final Map<Hardware, Hardware> toUpdate) {
        int updated = 0;
        for (final Map.Entry<Hardware, Hardware> entry : toUpdate.entrySet()) {
            try {
                updateHardware(entry.getKey(), entry.getValue());
                updated++;
            } catch (final DatabaseConnectionException e) {
                LARS_LOGGER.warn("Unexpected error updating hardware {}", entry.getValue(), e);
            }
        }
        return updated;
    }

    private int createAll(final Iterable<Hardware> toCreate) {
        int created = 0;
        for (final Hardware hardware : toCreate) {
            try {
                final Hardware createdHardware = foldingRepository.createHardware(hardware);
                LARS_LOGGER.info("Created hardware '{}' (ID: {})", createdHardware.hardwareName(), createdHardware.id());
                created++;
            } catch (final DatabaseConnectionException e) {
                LARS_LOGGER.warn("Unexpected error creating hardware {}", hardware, e);
            }
        }
        return created;
    }

    private void updateHardware(final Hardware updatedHardware, final Hardware existingHardware) {
        final Hardware updatedHardwareWithId = Hardware.updateWithId(existingHardware.id(), updatedHardware);
        foldingRepository.updateHardware(updatedHardwareWithId, existingHardware);

        LARS_LOGGER.info("""
            Updated hardware:
            {}
            ID: {}
            Multiplier: {} -> {}
            Average PPD: {} -> {}
            """,
            updatedHardware.hardwareName(),
            existingHardware.id(),
            existingHardware.multiplier(),
            updatedHardware.multiplier(),
            formatWithCommas(existingHardware.averagePpd()),
            formatWithCommas(updatedHardware.averagePpd()));
    }
}
