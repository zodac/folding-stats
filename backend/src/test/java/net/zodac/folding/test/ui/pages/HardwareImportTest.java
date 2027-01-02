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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import net.zodac.folding.rest.api.exception.FoldingRestException;
import net.zodac.folding.test.ui.util.BrowserType;
import net.zodac.folding.test.ui.util.FrontendLink;
import net.zodac.folding.test.ui.util.TestCompetitor;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.openqa.selenium.By;
import org.openqa.selenium.remote.LocalFileDetector;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Verifies that an admin can import a file of hardware on the {@link FrontendLink#ADMIN_URL} page.
 */
class HardwareImportTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(10L);
    private static final By FILE_INPUT = By.id("import_hardware_file");

    @TempDir
    private Path directory;

    @ParameterizedTest
    @EnumSource(BrowserType.class)
    void testImportHardware(final BrowserType browserType) throws FoldingRestException, IOException {
        log("Loading '%s' browser at '%s'", browserType.displayName(), FrontendLink.ADMIN_URL.url());
        final String hardwareName = "Imported by " + browserType.displayName() + " (C++ & 100%)";
        final Path validFile = Files.writeString(directory.resolve("valid.json"), String.format("""
            [{"hardwareName": "%1$s", "displayName": "%1$s", "hardwareMake": "AMD", "hardwareType": "GPU", "multiplier": 2, "averagePpd": 100}]
            """, hardwareName));
        final Path invalidFile = Files.writeString(directory.resolve("invalid.json"), "not JSON");

        executeWithDriver(browserType, driver -> {
            driver.setFileDetector(new LocalFileDetector()); // Sends the file to the browser's container
            driver.navigate().to(FrontendLink.ADMIN_URL.url());
            driver.findElement(By.id("login_username")).sendKeys(TestCompetitor.ADMIN_USERNAME);
            driver.findElement(By.id("login_password")).sendKeys(TestCompetitor.ADMIN_PASSWORD);
            driver.findElement(By.id("admin-form")).submit();
            new WebDriverWait(driver, TIMEOUT).until(ExpectedConditions.elementToBeClickable(By.id("import_hardware_button")));

            driver.findElement(FILE_INPUT).sendKeys(invalidFile.toString());
            assertToastContains(driver, "toast-failure-text", "Hardware import failed with code: 400");

            driver.findElement(FILE_INPUT).sendKeys(validFile.toString());
            assertToastContains(driver, "toast-success-text", "Hardware imported: 1 created, 0 updated, 0 unchanged");
        });

        TestCompetitor.deleteHardware(hardwareName);
    }

    private static void assertToastContains(final RemoteWebDriver driver, final String toastId, final String expectedText) {
        assertThat(new WebDriverWait(driver, TIMEOUT).until(ExpectedConditions.textToBePresentInElementLocated(By.id(toastId), expectedText)))
            .as("Expected a message with: %s", expectedText)
            .isTrue();
    }
}
