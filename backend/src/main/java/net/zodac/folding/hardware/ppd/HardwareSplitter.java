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

package net.zodac.folding.hardware.ppd;

import static java.util.stream.Collectors.toCollection;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.zodac.folding.common.util.CollectionUtils;
import net.zodac.folding.common.util.LoggerName;
import net.zodac.folding.hardware.Hardware;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Utility class used to filter {@link Collection}s of {@link Hardware}.
 *
 * <p>
 * Since we know the {@code hardwareName} of a {@link Hardware} is unique, we can use {@link HardwareNameComparator} to compare.
 */
public final class HardwareSplitter {

    private static final Logger LARS_LOGGER = LogManager.getLogger(LoggerName.LARS.get());

    private HardwareSplitter() {

    }

    /**
     * If any of the {@link Hardware} from the PPD source does <b>not</b> already exist in the DB, it will be returned to be created.
     *
     * @param fromSource the {@link Hardware} retrieved from the PPD source
     * @param inDb       the {@link Hardware} already existing in the DB
     * @return a {@link Collection} of the {@link Hardware} to be created, sorted according to {@link HardwareNameComparator}
     */
    public static Collection<Hardware> toCreate(final Collection<Hardware> fromSource, final Collection<Hardware> inDb) {
        // Hardware name is unique, we can use it as an identifier
        final Collection<String> fromSourceHardwareNames = getHardwareNames(fromSource);
        final Collection<String> inDbHardwareNames = getHardwareNames(inDb);

        final Set<String> hardwareNamesOnlyInSource = CollectionUtils.existsInFirstOnly(fromSourceHardwareNames, inDbHardwareNames);

        final Set<Hardware> toCreate = fromSource
            .stream()
            .filter(hardwareFromSource -> hardwareNamesOnlyInSource.contains(hardwareFromSource.hardwareName()))
            .collect(toCollection(() -> new TreeSet<>(HardwareNameComparator.create())));

        LARS_LOGGER.info("{} from source, {} in DB, {} to create", fromSource.size(), inDb.size(), toCreate.size());
        return toCreate;
    }

    /**
     * If any of the {@link Hardware} in the DB is not also listed in the data of the PPD source, it will be returned to be deleted.
     *
     * @param fromSource the {@link Hardware} retrieved from the PPD source
     * @param inDb       the {@link Hardware} already existing in the DB
     * @return a {@link Collection} of the {@link Hardware} to be deleted, sorted according to {@link HardwareNameComparator}
     */
    public static Collection<Hardware> toDelete(final Collection<Hardware> fromSource, final Collection<Hardware> inDb) {
        // Hardware name is unique, we can use it as an identifier
        final Collection<String> fromSourceHardwareNames = getHardwareNames(fromSource);
        final Collection<String> inDbHardwareNames = getHardwareNames(inDb);

        final Set<String> hardwareNamesNoLongerInSource = CollectionUtils.existsInFirstOnly(inDbHardwareNames, fromSourceHardwareNames);

        final Set<Hardware> toDelete = inDb
            .stream()
            .filter(hardwareInDb -> hardwareNamesNoLongerInSource.contains(hardwareInDb.hardwareName()))
            .collect(toCollection(() -> new TreeSet<>(HardwareNameComparator.create())));
        LARS_LOGGER.info("{} from source, {} in DB, {} to delete", fromSource.size(), inDb.size(), toDelete.size());
        return toDelete;
    }

    private static Collection<String> getHardwareNames(final Collection<Hardware> hardwares) {
        return hardwares
            .stream()
            .map(Hardware::hardwareName)
            .collect(toSet());
    }

    /**
     * If any of the {@link Hardware} from the PPD source <b>does</b> already exist in the DB, and the {@code multiplier} or {@code averagePpd} is
     * different, it will be returned to be updated.
     *
     * @param fromSource the {@link Hardware} retrieved from the PPD source
     * @param inDb       the {@link Hardware} already existing in the DB
     * @return a {@link Map} of the {@link Hardware} to be updated, where the key is the new {@link Hardware} and value is the DB {@link Hardware}
     */
    public static Map<Hardware, Hardware> toUpdate(final Collection<Hardware> fromSource, final Collection<Hardware> inDb) {
        final Map<String, Hardware> fromSourceHardware = new HashMap<>();
        for (final Hardware hardwareFromSource : fromSource) {
            fromSourceHardware.putIfAbsent(hardwareFromSource.hardwareName().toLowerCase(Locale.UK), hardwareFromSource);
        }

        final Map<String, Hardware> inDbHardware = inDb
            .stream()
            .collect(toMap(hardware -> hardware.hardwareName().toLowerCase(Locale.UK), hardware -> hardware));

        fromSourceHardware.keySet().retainAll(inDbHardware.keySet());
        final Map<Hardware, Hardware> sourceHardwareAlreadyInDb = fromSourceHardware.entrySet()
            .stream()
            .collect(toMap(Map.Entry::getValue, e -> inDbHardware.get(e.getKey())));

        final Map<Hardware, Hardware> toUpdate = new HashMap<>();
        for (final Map.Entry<Hardware, Hardware> entry : sourceHardwareAlreadyInDb.entrySet()) {
            final Hardware updatedHardware = entry.getKey();
            final Hardware existingHardware = entry.getValue();

            // Using BigDecimal since equality checks with doubles can be imprecise
            final BigDecimal updatedMultiplier = BigDecimal.valueOf(updatedHardware.multiplier());
            final BigDecimal existingMultiplier = BigDecimal.valueOf(existingHardware.multiplier());

            // We know the name is already equal, now we check multiplier and average PPD
            // If the stats have not changed since the last update, no need to update again now
            if (updatedMultiplier.compareTo(existingMultiplier) != 0 || updatedHardware.averagePpd() != existingHardware.averagePpd()) {
                toUpdate.put(updatedHardware, existingHardware);
            }
        }

        LARS_LOGGER.info("{} from source, {} in DB, {} to update", fromSource.size(), inDb.size(), toUpdate.size());
        return toUpdate;
    }
}
