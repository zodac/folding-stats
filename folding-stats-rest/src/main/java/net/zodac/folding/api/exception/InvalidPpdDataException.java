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

package net.zodac.folding.api.exception;

import java.io.Serial;
import net.zodac.folding.api.tc.ppd.PpdData;

/**
 * {@link Exception} thrown when a file cannot be converted to {@link PpdData}.
 */
public class InvalidPpdDataException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 4186360918527354820L;

    /**
     * Constructor taking in the error message.
     *
     * @param message the error message
     */
    public InvalidPpdDataException(final String message) {
        super(message);
    }

    /**
     * Constructor taking in the error message and a cause {@link Throwable}.
     *
     * @param message   the error message
     * @param throwable the cause {@link Throwable}
     */
    public InvalidPpdDataException(final String message, final Throwable throwable) {
        super(message, throwable);
    }
}
