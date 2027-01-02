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

package net.zodac.folding.test.integration.util.rest.request;

import static net.zodac.folding.security.EncodingUtils.encodeBasicAuthentication;
import static net.zodac.folding.test.integration.util.DummyAuthenticationData.ADMIN_USER;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import net.zodac.folding.hardware.Hardware;
import net.zodac.folding.rest.api.exception.FoldingRestException;
import net.zodac.folding.rest.api.header.ContentType;
import net.zodac.folding.rest.api.header.RestHeader;
import net.zodac.folding.rest.api.util.RestUtilConstants;
import net.zodac.folding.test.integration.util.TestConstants;

/**
 * Utility class for tests that import {@link Hardware} from a file.
 */
public final class HardwareImportUtils {

    private HardwareImportUtils() {

    }

    /**
     * Imports {@link Hardware} as an admin.
     *
     * @param fileContent the content of the file
     * @return the {@link HttpResponse}
     * @throws FoldingRestException thrown if an error occurs sending the HTTP request
     */
    public static HttpResponse<String> importHardware(final String fileContent) throws FoldingRestException {
        return importHardware(fileContent, ADMIN_USER.userName(), ADMIN_USER.password());
    }

    /**
     * Imports {@link Hardware} as the given system user.
     *
     * @param fileContent the content of the file
     * @param userName    the name of the system user
     * @param password    the password of the system user
     * @return the {@link HttpResponse}
     * @throws FoldingRestException thrown if an error occurs sending the HTTP request
     */
    public static HttpResponse<String> importHardware(final String fileContent, final String userName, final String password)
        throws FoldingRestException {
        final HttpRequest request = HttpRequest.newBuilder()
            .POST(HttpRequest.BodyPublishers.ofString(fileContent))
            .uri(URI.create(TestConstants.FOLDING_URL + "/hardware/import"))
            .header(RestHeader.CONTENT_TYPE.headerName(), ContentType.JSON.contentTypeValue())
            .header(RestHeader.AUTHORIZATION.headerName(), encodeBasicAuthentication(userName, password))
            .build();

        try {
            return RestUtilConstants.HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FoldingRestException("Error sending HTTP request to import hardware", e);
        } catch (final IOException e) {
            throw new FoldingRestException("Error sending HTTP request to import hardware", e);
        }
    }
}
