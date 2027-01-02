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

import java.util.Collection;
import java.util.List;
import java.util.Set;
import net.zodac.folding.hardware.Hardware;
import net.zodac.folding.hardware.HardwareType;

/**
 * The PPD and multiplier of some {@link Hardware}, independent of where it came from.
 *
 * <p>
 * Every source of PPD data (an API, a file, ...) converts its own format to this one, and nothing else in the system knows about that format.
 *
 * @param source        the name of the source, for logging
 * @param hardware      the valid {@link Hardware} from the source, without IDs
 * @param completeTypes the {@link HardwareType}s for which the source has <b>all</b> {@link Hardware}. Any other {@link Hardware} of these types no
 *                      longer exists, and can be deleted from the system. Must be empty if the source may only have some of the {@link Hardware}
 */
public record PpdData(String source, Collection<Hardware> hardware, Set<HardwareType> completeTypes) {

    /**
     * Constructs a {@link PpdData} with unmodifiable copies of the {@link Collection}s.
     *
     * @param source        the name of the source, for logging
     * @param hardware      the valid {@link Hardware} from the source, without IDs
     * @param completeTypes the {@link HardwareType}s for which the source has all {@link Hardware}
     */
    public PpdData {
        hardware = List.copyOf(hardware);
        completeTypes = Set.copyOf(completeTypes);
    }

    /**
     * Creates a {@link PpdData} from a source that may only have some of the {@link Hardware}, so nothing can be deleted because of it.
     *
     * @param source   the name of the source, for logging
     * @param hardware the valid {@link Hardware} from the source, without IDs
     * @return the created {@link PpdData}
     */
    public static PpdData createPartial(final String source, final Collection<Hardware> hardware) {
        return new PpdData(source, hardware, Set.of());
    }

    /**
     * Creates a {@link PpdData} from a source that has all {@link Hardware} of a {@link HardwareType}.
     *
     * @param source       the name of the source, for logging
     * @param hardware     the valid {@link Hardware} from the source, without IDs
     * @param completeType the {@link HardwareType} for which the source has all {@link Hardware}
     * @return the created {@link PpdData}
     */
    public static PpdData createComplete(final String source, final Collection<Hardware> hardware, final HardwareType completeType) {
        return new PpdData(source, hardware, Set.of(completeType));
    }
}
