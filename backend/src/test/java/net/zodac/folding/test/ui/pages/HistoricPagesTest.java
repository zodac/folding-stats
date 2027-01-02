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
import java.time.Month;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Stream;
import net.zodac.folding.rest.api.exception.FoldingRestException;
import net.zodac.folding.test.ui.util.BrowserType;
import net.zodac.folding.test.ui.util.FrontendLink;
import net.zodac.folding.test.ui.util.TestCompetitor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Verifies the stats shown by the historic pages, when they are chosen with the dropdowns of the page.
 */
class HistoricPagesTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(10L);
    private static final By STATS_TABLE = By.id("historic_table");

    // Last year, so that it always has to be chosen, and is never in the future
    private static final int YEAR = LocalDate.now(ZoneOffset.UTC).getYear() - 1;
    private static final LocalDate FIRST_DAY = LocalDate.of(YEAR, Month.MARCH, 9);

    private static final List<String> HOURLY_STATS = List.of("00:00 1,000 30", "01:00 10,000 5");
    private static final List<String> DAILY_STATS = List.of("9th 11,000 35", "10th 3,000 3", "11th 1,000 1");
    private static final List<String> MONTHLY_STATS = List.of("March 15,000 39", "April 200 2", "May 100 1");

    private static TestCompetitor competitor;

    @BeforeAll
    static void setUp() throws FoldingRestException, SQLException {
        competitor = TestCompetitor.create("Historic");
        competitor.addStats(FIRST_DAY.atTime(0, 15), 100L, 1_000L, 30);
        competitor.addStats(FIRST_DAY.atTime(1, 15), 1_100L, 11_000L, 35);
        competitor.addStats(FIRST_DAY.plusDays(1L).atTime(10, 15), 1_400L, 14_000L, 38);
        competitor.addStats(FIRST_DAY.plusDays(2L).atTime(10, 15), 1_500L, 15_000L, 39);
        competitor.addStats(FIRST_DAY.withMonth(Month.APRIL.getValue()).atTime(0, 15), 20L, 200L, 2);
        competitor.addStats(FIRST_DAY.withMonth(Month.MAY.getValue()).atTime(0, 15), 10L, 100L, 1);
    }

    @AfterAll
    static void tearDown() throws FoldingRestException {
        competitor.delete();
    }

    @ParameterizedTest
    @MethodSource("browserAndPageProvider")
    void testStatsAreShownAndSorted(final BrowserType browserType, final FrontendLink page, final List<String> expectedStats) {
        log("Loading '%s' browser at '%s'", browserType.displayName(), page.url());

        executeWithDriver(browserType, driver -> {
            driver.navigate().to(page.url());

            // The user or team is chosen last, as the stats are only loaded once there is one
            choose(driver, "year", String.valueOf(YEAR));
            if (!expectedStats.equals(MONTHLY_STATS)) {
                choose(driver, "month", "March");
            }
            if (expectedStats.equals(HOURLY_STATS)) {
                choose(driver, "day", "9th");
            }
            if (page.url().contains("user")) {
                choose(driver, "user", competitor.user().displayName());
            } else {
                choose(driver, "team", competitor.team().teamName());
            }

            final WebElement table = new WebDriverWait(driver, TIMEOUT)
                .until(ExpectedConditions.visibilityOfElementLocated(STATS_TABLE));
            assertThat(rowsOf(table))
                .isEqualTo(expectedStats);

            // The units go down, so sorting by them swaps the rows, and sorting again swaps them back
            final WebElement unitsHeader = table.findElements(By.tagName("th")).getLast();
            unitsHeader.click();
            assertThat(rowsOf(table))
                .isEqualTo(expectedStats.reversed());
            unitsHeader.click();
            assertThat(rowsOf(table))
                .isEqualTo(expectedStats);

            // The dates are in the order of time, not of their text
            final WebElement dateHeader = table.findElements(By.tagName("th")).getFirst();
            dateHeader.click();
            assertThat(rowsOf(table))
                .isEqualTo(expectedStats.reversed());
            dateHeader.click();
            assertThat(rowsOf(table))
                .isEqualTo(expectedStats);
        });
    }

    private static Stream<Arguments> browserAndPageProvider() {
        return BrowserType.getAllValues()
            .stream()
            .flatMap(browserType -> Stream.of(
                Arguments.of(browserType, FrontendLink.USER_HOURLY_URL, HOURLY_STATS),
                Arguments.of(browserType, FrontendLink.USER_DAILY_URL, DAILY_STATS),
                Arguments.of(browserType, FrontendLink.USER_MONTHLY_URL, MONTHLY_STATS),
                Arguments.of(browserType, FrontendLink.TEAM_HOURLY_URL, HOURLY_STATS),
                Arguments.of(browserType, FrontendLink.TEAM_DAILY_URL, DAILY_STATS),
                Arguments.of(browserType, FrontendLink.TEAM_MONTHLY_URL, MONTHLY_STATS)
            ));
    }

    private static void choose(final WebDriver driver, final String dropdownName, final String option) {
        final WebDriverWait wait = new WebDriverWait(driver, TIMEOUT);
        final WebElement dropdown = driver.findElement(By.id(dropdownName + "_dropdown_root"));
        dropdown.click();

        final By optionBy = By.xpath(String.format("//div[@id='%s_dropdown']/button[text()='%s']", dropdownName, option));
        wait.until(ExpectedConditions.elementToBeClickable(optionBy)).click();
        assertThat(dropdown.getText())
            .as("Expected the %s dropdown to show what was chosen", dropdownName)
            .isEqualTo(option);
    }

    private static List<String> rowsOf(final WebElement table) {
        return table.findElements(By.cssSelector("tbody tr"))
            .stream()
            .map(WebElement::getText)
            .toList();
    }
}
