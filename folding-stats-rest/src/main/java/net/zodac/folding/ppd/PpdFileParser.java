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

import java.util.Collection;
import java.util.List;
import net.zodac.folding.api.exception.InvalidPpdDataException;
import net.zodac.folding.api.tc.Hardware;
import net.zodac.folding.api.tc.lars.LarsGpuResponse;
import net.zodac.folding.api.tc.ppd.PpdData;
import net.zodac.folding.lars.LarsConverter;
import net.zodac.folding.rest.api.tc.request.HardwareRequest;
import net.zodac.folding.rest.api.util.RestUtilConstants;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

/**
 * Converts the content of a JSON file to {@link PpdData}.
 *
 * <p>
 * The file can have one of two formats:
 * <ul>
 *     <li>An array of {@link HardwareRequest}s, which is also how the system returns its own {@link Hardware}</li>
 *     <li>A saved response of the LARS PPD database, as described in {@link LarsGpuResponse}</li>
 * </ul>
 */
public final class PpdFileParser {

    private static final String SOURCE = "file";

    private PpdFileParser() {

    }

    /**
     * Converts the content of a JSON file to {@link PpdData}. A file may only have some of the {@link Hardware}, so it is never complete.
     *
     * @param json the content of the file
     * @return the {@link PpdData}, with at least one {@link Hardware}
     * @throws InvalidPpdDataException                                thrown if the file is not in a known format, or has no valid {@link Hardware}
     * @throws net.zodac.folding.api.exception.ValidationException thrown if any {@link HardwareRequest} is not valid
     */
    public static PpdData parse(final String json) {
        final Collection<Hardware> hardware = parseHardware(json);
        if (hardware.isEmpty()) {
            throw new InvalidPpdDataException("No valid hardware found in the file");
        }
        return PpdData.createPartial(SOURCE, hardware);
    }

    private static Collection<Hardware> parseHardware(final String json) {
        try {
            final JsonNode root = RestUtilConstants.JSON_MAPPER.readTree(json);
            return root.isArray()
                ? toHardware(RestUtilConstants.JSON_MAPPER.treeToValue(root, HardwareRequest[].class))
                : LarsConverter.toHardware(RestUtilConstants.JSON_MAPPER.treeToValue(root, LarsGpuResponse.class));
        } catch (final JacksonException e) {
            throw new InvalidPpdDataException("The file is not valid JSON, or does not have the expected fields", e);
        }
    }

    private static Collection<Hardware> toHardware(final HardwareRequest... hardwareRequests) {
        for (final HardwareRequest hardwareRequest : hardwareRequests) {
            hardwareRequest.validate();
        }

        return List.of(hardwareRequests)
            .stream()
            .map(Hardware::createWithoutId)
            .toList();
    }
}
