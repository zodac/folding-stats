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

package net.zodac.folding.competition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collection;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link StatsLock}.
 */
class StatsLockTest {

    private static final long TIMEOUT_MILLISECONDS = 5_000L;
    private static final long WAIT_MILLISECONDS = 200L;

    @Test
    void whenRunningTwoTasks_thenSecondTaskWaitsForFirst() throws InterruptedException {
        final Collection<String> events = new ConcurrentLinkedQueue<>();
        final CountDownLatch firstStarted = new CountDownLatch(1);
        final CountDownLatch firstCanFinish = new CountDownLatch(1);

        final Thread first = Thread.ofVirtual().start(() -> StatsLock.runExclusively(() -> {
            firstStarted.countDown();
            await(firstCanFinish);
            events.add("first");
        }));
        assertThat(firstStarted.await(TIMEOUT_MILLISECONDS, TimeUnit.MILLISECONDS))
            .isTrue();

        final Thread second = Thread.ofVirtual().start(() -> StatsLock.runExclusively(() -> events.add("second")));
        second.join(WAIT_MILLISECONDS);
        assertThat(events)
            .as("Expected the second task to wait")
            .isEmpty();

        firstCanFinish.countDown();
        first.join(TIMEOUT_MILLISECONDS);
        second.join(TIMEOUT_MILLISECONDS);
        assertThat(events)
            .containsExactly("first", "second");
    }

    private static void await(final CountDownLatch latch) {
        try {
            assertThat(latch.await(TIMEOUT_MILLISECONDS, TimeUnit.MILLISECONDS))
                .isTrue();
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
