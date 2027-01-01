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

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import net.zodac.folding.api.tc.Hardware;
import net.zodac.folding.api.tc.HardwareMake;
import net.zodac.folding.api.tc.HardwareType;
import net.zodac.folding.api.tc.lars.LarsGpu;
import net.zodac.folding.api.tc.lars.LarsGpuResponse;
import net.zodac.folding.api.tc.ppd.PpdData;
import net.zodac.folding.rest.api.util.RestUtilConstants;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link HttpLarsRetriever}.
 */
class HttpLarsRetrieverTest {

    private static final LarsGpu VALID_GPU = new LarsGpu("name", "detailedName", "NVIDIA", 1, 1.50d, 100L);

    @Test
    void whenRetrievingGpus_givenValidGpu_thenHardwareIsReturned() throws IOException {
        final PpdData result = retrieveGpus(HttpURLConnection.HTTP_OK, VALID_GPU);

        assertThat(result.hardware())
            .containsExactly(Hardware.create(Hardware.EMPTY_HARDWARE_ID, "detailedName", "name", HardwareMake.NVIDIA, HardwareType.GPU, 1.50d, 100L));
        assertThat(result.completeTypes())
            .as("Expected LARS to have all GPUs, but not any other type")
            .containsExactly(HardwareType.GPU);
    }

    @Test
    void whenRetrievingGpus_givenGpusWithAnInvalidValue_thenOnlyValidGpuIsReturned() throws IOException {
        final PpdData result = retrieveGpus(HttpURLConnection.HTTP_OK,
            VALID_GPU,
            new LarsGpu("name", "", "NVIDIA", 1, 1.50d, 100L),
            new LarsGpu("", "noName", "NVIDIA", 1, 1.50d, 100L),
            new LarsGpu("name", "invalidMake", "unknown", 1, 1.50d, 100L),
            new LarsGpu("name", "noMultiplier", "NVIDIA", 1, 0.00d, 100L),
            new LarsGpu("name", "noPpd", "NVIDIA", 1, 1.50d, 0L)
        );

        assertThat(result.hardware())
            .extracting(Hardware::hardwareName)
            .containsExactly("detailedName");
    }

    @Test
    void whenRetrievingGpus_givenErrorResponse_thenNoHardwareIsReturned() throws IOException {
        final PpdData result = retrieveGpus(HttpURLConnection.HTTP_UNAVAILABLE, VALID_GPU);

        assertThat(result.hardware())
            .isEmpty();
    }

    private static PpdData retrieveGpus(final int statusCode, final LarsGpu... gpus) throws IOException {
        final Collection<LarsGpu> rankedGpus = List.of(gpus);
        final byte[] response = RestUtilConstants.JSON_MAPPER.writeValueAsString(new LarsGpuResponse(rankedGpus)).getBytes(StandardCharsets.UTF_8);

        final HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(statusCode, response.length);
                exchange.getResponseBody().write(response);
            }
        });
        server.start();

        try {
            final InetSocketAddress address = server.getAddress();
            return HttpLarsRetriever.create().retrieveGpus(String.format("http://%s:%d/", address.getAddress().getHostAddress(), address.getPort()));
        } finally {
            server.stop(0);
        }
    }
}
