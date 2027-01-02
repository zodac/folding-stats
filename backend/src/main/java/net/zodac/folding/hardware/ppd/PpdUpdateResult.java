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

import net.zodac.folding.hardware.Hardware;

/**
 * What changed when the {@link Hardware} in the system was updated from some {@link PpdData}.
 *
 * @param created   the number of {@link Hardware} that was created
 * @param updated   the number of {@link Hardware} that had a new multiplier or average PPD
 * @param deleted   the number of {@link Hardware} that was deleted
 * @param unchanged the number of {@link Hardware} in the {@link PpdData} that was neither created nor updated
 */
public record PpdUpdateResult(int created, int updated, int deleted, int unchanged) {

}
