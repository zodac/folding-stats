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

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import net.zodac.folding.test.ui.model.Attribute;
import net.zodac.folding.test.ui.model.NavigationBar;
import net.zodac.folding.test.ui.model.Tag;
import net.zodac.folding.test.ui.util.BrowserType;
import net.zodac.folding.test.ui.util.FrontendLink;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/**
 * Verifies the UI contents of the {@link FrontendLink#INDEX_URL} page.
 */
class IndexTest {

    private static final int PAGE_INDEX_IN_NAVIGATION_BAR = 0;
    private static final FrontendLink FRONTEND_LINK = FrontendLink.INDEX_URL;
    private static final int LEADERBOARD_INDEX = 1;
    private static final int NONE = -1;

    @ParameterizedTest
    @EnumSource(BrowserType.class)
    void testLoadIndexPage(final BrowserType browserType) {
        log("Loading '%s' browser at '%s'", browserType.displayName(), FRONTEND_LINK.url());

        executeWithDriver(browserType, driver -> {
            driver.navigate().to(FRONTEND_LINK.url());

            // Checking active navigation link, and other links are inactive
            final WebElement navigationBar = driver.findElement(NavigationBar.NAVIGATION_BAR);
            final WebElement navigationBarLinksParent = navigationBar.findElement(NavigationBar.LINKS_PARENT);
            final List<WebElement> navigationBarLinks = navigationBarLinksParent.findElements(NavigationBar.LINKS);

            assertThat(navigationBarLinks)
                .hasSize(NavigationBar.EXPECTED_NUMBER_OF_LINKS);

            for (int i = 0; i < NavigationBar.EXPECTED_NUMBER_OF_LINKS; i++) {
                final WebElement navigationBarLink = navigationBarLinks.get(i);

                // Child <a> element will have a class 'active' to indicate the link is the active one
                // Only the expected link should have this class
                final WebElement navigationBarLinkChild = navigationBarLink.findElement(Tag.A);

                if (i == PAGE_INDEX_IN_NAVIGATION_BAR) {
                    assertThat(navigationBarLinkChild.getDomAttribute(Attribute.CLASS))
                        .as("Expected '%s' link to be active at index %d", navigationBarLink.getText(), PAGE_INDEX_IN_NAVIGATION_BAR)
                        .contains(NavigationBar.EXPECTED_ACTIVE_LINK_CLASS);
                } else {
                    assertThat(navigationBarLinkChild.getDomAttribute(Attribute.CLASS))
                        .as("Did not expect '%s' link to be active at index %d", navigationBarLink.getText(), i)
                        .doesNotContain(NavigationBar.EXPECTED_ACTIVE_LINK_CLASS);
                }
            }

            // Verifying viewing tabs and content divs exist, and the leaderboard is loaded by default
            final List<WebElement> viewingButtons = findViewingButtons(driver);
            assertThat(viewingButtons)
                .extracting(WebElement::getText)
                .containsExactly("Summary", "Leaderboard", "Team Stats", "Category Leaderboard");

            final List<WebElement> mainDivs = findMainDivs(driver);
            assertThat(mainDivs)
                .extracting(mainDiv -> mainDiv.getDomAttribute(Attribute.ID))
                .containsExactly("summary_div", "leaderboard_div", "stats_div", "category_div");

            assertOnlyOneIsShown(viewingButtons, mainDivs, LEADERBOARD_INDEX);
        });
    }

    @ParameterizedTest
    @EnumSource(BrowserType.class)
    void testViewingButtons(final BrowserType browserType) {
        log("Loading '%s' browser at '%s'", browserType.displayName(), FRONTEND_LINK.url());

        executeWithDriver(browserType, driver -> {
            driver.navigate().to(FRONTEND_LINK.url());

            final List<WebElement> viewingButtons = findViewingButtons(driver);
            final List<WebElement> mainDivs = findMainDivs(driver);
            assertOnlyOneIsShown(viewingButtons, mainDivs, LEADERBOARD_INDEX);

            // Click the button of the open div, to disable it and close its div
            click(viewingButtons.get(LEADERBOARD_INDEX));
            assertOnlyOneIsShown(viewingButtons, mainDivs, NONE);

            // Click each of the other buttons, to enable it and open its div, then again to disable it and close its div
            for (final int index : List.of(0, 2, 3)) {
                click(viewingButtons.get(index));
                assertOnlyOneIsShown(viewingButtons, mainDivs, index);

                click(viewingButtons.get(index));
                assertOnlyOneIsShown(viewingButtons, mainDivs, NONE);
            }

            // Back to the default state
            click(viewingButtons.get(LEADERBOARD_INDEX));
            assertOnlyOneIsShown(viewingButtons, mainDivs, LEADERBOARD_INDEX);
        });
    }

    @ParameterizedTest
    @EnumSource(BrowserType.class)
    void testSummaryTable(final BrowserType browserType) {
        log("Loading '%s' browser at '%s', viewing summary table", browserType.displayName(), FRONTEND_LINK.url());

        executeWithDriver(browserType, driver -> {
            driver.navigate().to(FRONTEND_LINK.url());

            final WebElement summaryDiv = driver.findElement(By.id("summary_div"));
            assertThat(summaryDiv.getDomAttribute(Attribute.CLASS))
                .contains("collapse")
                .doesNotContain("show");
        });
    }

    @ParameterizedTest
    @EnumSource(BrowserType.class)
    void testLeaderboardTable(final BrowserType browserType) {
        log("Loading '%s' browser at '%s', viewing leaderboard table", browserType.displayName(), FRONTEND_LINK.url());

        executeWithDriver(browserType, driver -> {
            driver.navigate().to(FRONTEND_LINK.url());

            final WebElement leaderboardDiv = driver.findElement(By.id("leaderboard_div"));
            assertThat(leaderboardDiv.getDomAttribute(Attribute.CLASS)).contains(
                "collapse",
                "show"
            );
        });
    }

    @ParameterizedTest
    @EnumSource(BrowserType.class)
    void testTeamStatsTable(final BrowserType browserType) {
        log("Loading '%s' browser at '%s', viewing team stats table", browserType.displayName(), FRONTEND_LINK.url());

        executeWithDriver(browserType, driver -> {
            driver.navigate().to(FRONTEND_LINK.url());

            final WebElement teamStatsDiv = driver.findElement(By.id("stats_div"));
            assertThat(teamStatsDiv.getDomAttribute(Attribute.CLASS))
                .contains("collapse")
                .doesNotContain("show");
        });
    }

    @ParameterizedTest
    @EnumSource(BrowserType.class)
    void testCategoryTable(final BrowserType browserType) {
        log("Loading '%s' browser at '%s', viewing category table", browserType.displayName(), FRONTEND_LINK.url());

        executeWithDriver(browserType, driver -> {
            driver.navigate().to(FRONTEND_LINK.url());

            final WebElement categoryDiv = driver.findElement(By.id("category_div"));
            assertThat(categoryDiv.getDomAttribute(Attribute.CLASS))
                .contains("collapse")
                .doesNotContain("show");
        });
    }

    private static List<WebElement> findViewingButtons(final WebDriver driver) {
        return driver.findElement(By.id("view_buttons")).findElements(By.tagName("button"));
    }

    private static List<WebElement> findMainDivs(final WebDriver driver) {
        return driver.findElement(By.id("main_parent")).findElements(By.tagName("div"));
    }

    private static void click(final WebElement viewingButton) {
        viewingButton.click();
        try {
            Thread.sleep(Duration.ofSeconds(1L)); // For the animation of the div
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void assertOnlyOneIsShown(final List<? extends WebElement> viewingButtons, final List<? extends WebElement> mainDivs,
        final int shownIndex) {
        for (int i = 0; i < viewingButtons.size(); i++) {
            final boolean isShown = i == shownIndex;
            assertThat(viewingButtons.get(i).getDomAttribute(Attribute.CLASS))
                .as("Expected button %d to be %s", i, isShown ? "enabled" : "disabled")
                .contains(isShown ? "btn-success" : "btn-primary")
                .doesNotContain(isShown ? "btn-primary" : "btn-success");

            final List<String> divClasses = List.of(Objects.requireNonNull(mainDivs.get(i).getDomAttribute(Attribute.CLASS)).split(" "));
            assertThat(divClasses)
                .contains("collapse");
            assertThat(divClasses.contains("show"))
                .as("Expected div %d to be %s", i, isShown ? "open" : "closed")
                .isEqualTo(isShown);
        }
    }
}
