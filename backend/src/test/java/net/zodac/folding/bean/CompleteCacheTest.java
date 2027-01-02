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

package net.zodac.folding.bean;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link CompleteCache}.
 */
class CompleteCacheTest {

    @Test
    void whenGettingAll_givenCacheIsAlreadyLoaded_thenDatabaseIsNotReadAgain() {
        final AtomicInteger numberOfLoads = new AtomicInteger(0);
        final CompleteCache<Entry> cache = new CompleteCache<>(Entry::id);

        for (int i = 0; i < 3; i++) {
            final List<Entry> loaded = List.copyOf(cache.getAll(() -> {
                numberOfLoads.incrementAndGet();
                return List.of(new Entry(1, "db"));
            }));
            assertThat(loaded)
                .containsExactly(new Entry(1, "db"));
        }

        assertThat(numberOfLoads)
            .hasValue(1);
    }

    @Test
    void whenGettingAll_givenValueWasCachedBeforeLoading_thenCachedValueIsKept_andOthersAreLoaded() {
        final CompleteCache<Entry> cache = new CompleteCache<>(Entry::id);
        cache.put(new Entry(1, "updated"));

        assertThat(cache.getAll(() -> List.of(new Entry(1, "db"), new Entry(2, "db"))))
            .containsExactlyInAnyOrder(new Entry(1, "updated"), new Entry(2, "db"));
    }

    @Test
    void whenGettingSingleValue_givenValueIsPutThenRemoved_thenItIsOnlyReturnedWhileCached() {
        final CompleteCache<Entry> cache = new CompleteCache<>(Entry::id);
        assertThat(cache.get(1))
            .isEmpty();

        cache.put(new Entry(1, "value"));
        assertThat(cache.get(1))
            .contains(new Entry(1, "value"));
        assertThat(cache)
            .hasToString("{1=Entry[id=1, name=value]}");

        cache.remove(1);
        assertThat(cache.get(1))
            .isEmpty();
    }

    @Test
    void whenClearing_givenCachedValues_thenNoneAreReturned() {
        final CompleteCache<Entry> cache = new CompleteCache<>(Entry::id);
        cache.getAll(() -> List.of(new Entry(1, "db")));

        cache.clear();

        assertThat(cache.getAll(() -> List.of(new Entry(1, "db"))))
            .isEmpty();
    }

    private record Entry(int id, String name) {

    }
}
