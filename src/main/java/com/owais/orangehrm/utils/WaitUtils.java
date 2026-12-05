package com.owais.orangehrm.utils;

import com.owais.orangehrm.config.ConfigReader;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.List;

/**
 * Explicit waits only. Every wait in this framework goes through here so
 * timeouts stay consistent and no test ever relies on Thread.sleep or an
 * implicit wait.
 */
public final class WaitUtils {

    private WaitUtils() {
    }

    public static WebDriverWait wait(WebDriver driver) {
        return new WebDriverWait(driver, Duration.ofSeconds(ConfigReader.explicitWaitSeconds()));
    }

    public static WebDriverWait wait(WebDriver driver, int seconds) {
        return new WebDriverWait(driver, Duration.ofSeconds(seconds));
    }

    public static WebElement waitForVisibility(WebDriver driver, By locator) {
        return wait(driver).until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    public static WebElement waitForVisibility(WebDriver driver, By locator, int seconds) {
        return wait(driver, seconds).until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    public static WebElement waitForClickable(WebDriver driver, By locator) {
        return wait(driver).until(ExpectedConditions.elementToBeClickable(locator));
    }

    public static WebElement waitForPresence(WebDriver driver, By locator) {
        return wait(driver).until(ExpectedConditions.presenceOfElementLocated(locator));
    }

    public static List<WebElement> waitForAllVisible(WebDriver driver, By locator) {
        return wait(driver).until(ExpectedConditions.visibilityOfAllElementsLocatedBy(locator));
    }

    public static List<WebElement> waitForAllVisible(WebDriver driver, By locator, int seconds) {
        return wait(driver, seconds).until(ExpectedConditions.visibilityOfAllElementsLocatedBy(locator));
    }

    /**
     * Waits until at least one element matching the locator is displayed.
     * visibilityOfElementLocated only inspects the FIRST match, so when a
     * page contains a hidden element that also matches (e.g. a template
     * span), it can time out even though a visible match is on screen —
     * the 2026-12-03 PIM search failures showed the records text in the
     * failure screenshot while the wait timed out. This checks them all.
     */
    public static WebElement waitForAnyVisible(WebDriver driver, By locator, int seconds) {
        return wait(driver, seconds).until(d -> {
            for (WebElement element : d.findElements(locator)) {
                try {
                    if (element.isDisplayed()) {
                        return element;
                    }
                } catch (org.openqa.selenium.StaleElementReferenceException stale) {
                    // Re-rendered mid-check; the next poll re-finds them.
                }
            }
            return null;
        });
    }

    /**
     * Waits until an input's current value is non-empty. Vue forms on
     * the demo render their inputs before the record data arrives, so
     * a visible input can still hold an empty value (My Info identity
     * read returned all-empty on 2026-12-04).
     */
    public static WebElement waitForNonEmptyValue(WebDriver driver, By locator, int seconds) {
        return wait(driver, seconds).until(d -> {
            for (WebElement element : d.findElements(locator)) {
                try {
                    String value = element.getAttribute("value");
                    if (value != null && !value.isBlank()) {
                        return element;
                    }
                } catch (org.openqa.selenium.StaleElementReferenceException stale) {
                    // Re-rendered mid-check; the next poll re-finds it.
                }
            }
            return null;
        });
    }

    public static boolean waitForInvisibility(WebDriver driver, By locator) {
        return wait(driver).until(ExpectedConditions.invisibilityOfElementLocated(locator));
    }

    public static boolean waitForText(WebDriver driver, By locator, String text) {
        return wait(driver).until(ExpectedConditions.textToBePresentInElementLocated(locator, text));
    }

    public static boolean waitForUrlToContain(WebDriver driver, String fragment) {
        return wait(driver).until(ExpectedConditions.urlContains(fragment));
    }

    public static boolean waitForTitleToContain(WebDriver driver, String fragment) {
        return wait(driver).until(ExpectedConditions.titleContains(fragment));
    }
}
