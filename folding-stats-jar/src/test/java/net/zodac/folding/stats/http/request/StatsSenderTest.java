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

package net.zodac.folding.stats.http.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import net.zodac.folding.api.exception.ExternalConnectionException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link StatsSender}.
 */
class StatsSenderTest {

    private final Collection<String> cacheControlHeaders = new ConcurrentLinkedQueue<>();
    private final AtomicInteger numberOfRequests = new AtomicInteger(0);
    private HttpServer server;
    private int statusCode = HttpURLConnection.HTTP_OK;
    private boolean bodyEmpty;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            cacheControlHeaders.add(exchange.getRequestHeaders().getFirst("Cache-Control"));
            final byte[] body = (bodyEmpty ? " " : "Response " + numberOfRequests.incrementAndGet()).getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(statusCode, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void whenSendingRequest_givenOneAttemptOrFewer_thenFirstResponseIsReturned() throws ExternalConnectionException {
        assertThat(StatsSender.sendRequestWithRetries(url(), 1).body())
            .isEqualTo("Response 1");
        assertThat(StatsSender.sendRequestWithRetries(url(), 0).body())
            .isEqualTo("Response 2");
    }

    @Test
    void whenSendingRequest_thenCachedResponseIsNotAccepted() throws ExternalConnectionException {
        StatsSender.sendRequestWithRetries(url(), 1);
        assertThat(cacheControlHeaders)
            .containsExactly("no-cache no-store");
    }

    @Test
    void whenSendingRequest_givenManyAttempts_thenSecondResponseIsReturned_asFirstMayBeCached() throws ExternalConnectionException {
        assertThat(StatsSender.sendRequestWithRetries(url(), 5).body())
            .isEqualTo("Response 2");
        assertThat(numberOfRequests)
            .hasValue(2);
    }

    @Test
    void whenSendingRequest_givenInvalidResponse_thenExceptionIsThrown() {
        statusCode = HttpURLConnection.HTTP_INTERNAL_ERROR;
        assertThatThrownBy(() -> StatsSender.sendRequestWithRetries(url(), 1))
            .isInstanceOf(ExternalConnectionException.class)
            .hasMessageContaining("500");

        statusCode = HttpURLConnection.HTTP_OK;
        bodyEmpty = true;
        assertThatThrownBy(() -> StatsSender.sendRequestWithRetries(url(), 1))
            .isInstanceOf(ExternalConnectionException.class)
            .hasMessageContaining("Empty");
    }

    private String url() {
        return "http://" + server.getAddress().getAddress().getHostAddress() + ':' + server.getAddress().getPort();
    }
}
