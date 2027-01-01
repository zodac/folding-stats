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

package net.zodac.folding.test.ui.pages;

import static net.zodac.folding.test.ui.util.Executor.executeWithDriver;
import static net.zodac.folding.test.ui.util.Logger.log;
import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import net.zodac.folding.rest.api.exception.FoldingRestException;
import net.zodac.folding.test.ui.util.BrowserType;
import net.zodac.folding.test.ui.util.FrontendLink;
import net.zodac.folding.test.ui.util.TestCompetitor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Verifies that the pages listing the requested changes of users show when they were requested.
 */
class UserChangesTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(10L);

    // Yesterday, as only recent changes are shown
    private static final LocalDateTime REQUESTED = LocalDate.now(ZoneOffset.UTC).minusDays(1L).atTime(4, 5);
    private static final String EXPECTED_TIMESTAMP =
        String.format("%d/%d/%d 04:05", REQUESTED.getYear(), REQUESTED.getMonthValue(), REQUESTED.getDayOfMonth());

    private static TestCompetitor competitor;

    @BeforeAll
    static void setUp() throws FoldingRestException, SQLException {
        competitor = TestCompetitor.create("Changes");
        competitor.requestChange(REQUESTED);
    }

    @AfterAll
    static void tearDown() throws FoldingRestException {
        competitor.delete();
    }

    @ParameterizedTest
    @EnumSource(BrowserType.class)
    void testRequestsPageShowsPendingChange(final BrowserType browserType) {
        log("Loading '%s' browser at '%s'", browserType.displayName(), FrontendLink.REQUESTS_URL.url());

        executeWithDriver(browserType, driver -> {
            driver.navigate().to(FrontendLink.REQUESTS_URL.url());
            assertPendingChangeIsShown(driver);
        });
    }

    @ParameterizedTest
    @EnumSource(BrowserType.class)
    void testAdminPageShowsPendingChange(final BrowserType browserType) {
        log("Loading '%s' browser at '%s'", browserType.displayName(), FrontendLink.ADMIN_URL.url());

        executeWithDriver(browserType, driver -> {
            driver.navigate().to(FrontendLink.ADMIN_URL.url());
            driver.findElement(By.id("login_username")).sendKeys(TestCompetitor.ADMIN_USERNAME);
            driver.findElement(By.id("login_password")).sendKeys(TestCompetitor.ADMIN_PASSWORD);
            driver.findElement(By.id("admin-form")).submit();
            assertPendingChangeIsShown(driver);
        });
    }

    private static void assertPendingChangeIsShown(final WebDriver driver) {
        final WebDriverWait wait = new WebDriverWait(driver, TIMEOUT);
        wait.until(ExpectedConditions.elementToBeClickable(By.id("pending_user_changes_button"))).click();

        final By changeRow = By.cssSelector("#pending_user_changes_table tbody tr");
        assertThat(wait.until(ExpectedConditions.visibilityOfElementLocated(changeRow)).getText())
            .contains(competitor.user().foldingUserName())
            .contains(EXPECTED_TIMESTAMP + ' ' + EXPECTED_TIMESTAMP);
    }
}
