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

import java.util.concurrent.locks.ReentrantLock;

/**
 * Utility class to prevent the stats from being updated, stored or reset at the same time.
 *
 * <p>
 * Each scheduled job has its own thread, so the end of month can start while the last stats update of the month is still running.
 */
public final class StatsLock {

    private static final ReentrantLock LOCK = new ReentrantLock(true);

    private StatsLock() {

    }

    /**
     * Runs a task as soon as no other thread is running one. A task can itself call this again.
     *
     * @param task the task to run
     */
    public static void runExclusively(final Runnable task) {
        LOCK.lock();
        try {
            task.run();
        } finally {
            LOCK.unlock();
        }
    }
}
