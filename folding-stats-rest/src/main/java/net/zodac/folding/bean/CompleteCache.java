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

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * Cache for values that are also retrieved all at once, so must either hold every value in the database, or know that it does not.
 *
 * <p>
 * Nothing is evicted or expires, since a cache that is missing some values cannot be used to retrieve all of them.
 *
 * @param <V> the type of the cached values
 */
final class CompleteCache<V> {

    private final Map<Integer, V> values = new ConcurrentHashMap<>();
    private final AtomicBoolean complete = new AtomicBoolean(false);
    private final ToIntFunction<? super V> idExtractor;

    /**
     * Constructs a {@link CompleteCache}.
     *
     * @param idExtractor the function to retrieve the ID of a value
     */
    CompleteCache(final ToIntFunction<? super V> idExtractor) {
        this.idExtractor = idExtractor;
    }

    /**
     * Retrieves all values. The first call loads them from the database, even if some have already been cached by {@link #put(Object)}.
     *
     * @param loader retrieves all values from the database
     * @return an unmodifiable copy of all values
     */
    Collection<V> getAll(final Supplier<? extends Collection<V>> loader) {
        if (!complete.get()) {
            for (final V value : loader.get()) {
                // Anything already cached was put there by a later update
                values.putIfAbsent(idExtractor.applyAsInt(value), value);
            }
            complete.set(true);
        }

        return List.copyOf(values.values());
    }

    /**
     * Retrieves a single value, if it is cached.
     *
     * @param id the ID of the value
     * @return an {@link Optional} of the cached value
     */
    Optional<V> get(final int id) {
        return Optional.ofNullable(values.get(id));
    }

    /**
     * Adds or replaces a value.
     *
     * @param value the value to cache
     */
    void put(final V value) {
        values.put(idExtractor.applyAsInt(value), value);
    }

    /**
     * Removes a value that has been deleted from the database.
     *
     * @param id the ID of the value
     */
    void remove(final int id) {
        values.remove(id);
    }

    /**
     * Removes all values, after they have all been deleted from the database.
     */
    void clear() {
        values.clear();
    }

    @Override
    public String toString() {
        return values.toString();
    }
}
