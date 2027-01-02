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

package net.zodac.folding.test.ui.util;

import java.util.function.Consumer;
import org.openqa.selenium.remote.RemoteWebDriver;

/**
 * Utility class used to help execute tests.
 */
public final class Executor {

    private Executor() {

    }

    /**
     * Executes a test with a {@link RemoteWebDriver}. Closes the {@link RemoteWebDriver} after the test is completed.
     *
     * @param browserType the {@link BrowserType} to execute the test on, which creates the {@link RemoteWebDriver}
     * @param test        the test to be executed, using the {@link RemoteWebDriver}
     */
    public static void executeWithDriver(final BrowserType browserType, final Consumer<? super RemoteWebDriver> test) {
        final RemoteWebDriver driver = RemoteWebDriverFactory.create(browserType);
        try {
            // Just after starting, Chrome can reload its certificate checks, which drops the connections of the page being loaded: some or all of
            // the page is then missing (ERR_CERT_VERIFIER_CHANGED). That only happens to the first page, so it must not be the one under test.
            driver.navigate().to(FrontendLink.USER_HOURLY_URL.url());

            test.accept(driver);
        } finally {
            driver.quit();
        }
    }
}
