package com.owais.orangehrm.pages;

import com.owais.orangehrm.utils.WaitUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.PageFactory;

/**
 * Base for all page objects. Every interaction goes through an explicit
 * wait — no direct driver.findElement() calls in page classes.
 */
public abstract class BasePage {

    protected final WebDriver driver;

    protected BasePage(WebDriver driver) {
        this.driver = driver;
        PageFactory.initElements(driver, this);
    }

    // OrangeHRM shows a loading overlay (spinner) while a page or form
    // is still rendering/saving. A click issued while it is up is
    // intercepted, and elementToBeClickable does not wait for the
    // overlay to go away — the element is "clickable" underneath it.
    private static final By LOADING_SPINNER = By.cssSelector(
            ".oxd-loading-spinner, .oxd-loading-spinner-container");

    /** Best-effort wait (up to 10s) for the loading overlay to clear. */
    protected void waitForLoadingToClear() {
        long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline) {
            boolean anyVisible = driver.findElements(LOADING_SPINNER).stream()
                    .anyMatch(e -> {
                        try {
                            return e.isDisplayed();
                        } catch (StaleElementReferenceException stale) {
                            return false;
                        }
                    });
            if (!anyVisible) {
                return;
            }
            try {
                Thread.sleep(500);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    protected void click(By locator) {
        // The OrangeHRM page re-renders while it loads, so an element found
        // by the wait can go stale before the click lands. Re-find it and
        // retry instead of failing on the first stale element. Also retry
        // when the click is intercepted: the loading overlay covers the
        // button while the page settles — the 2026-12-03 "Add employees
        // with different name combinations" failure was intercepted at
        // PimPage.addEmployee Save even after 3 quick retries, because
        // the overlay outlasted 1s pauses. Wait for the overlay to clear,
        // scroll the element into view, and retry up to 5 times.
        for (int attempt = 0; attempt < 5; attempt++) {
            try {
                waitForLoadingToClear();
                WebElement element = WaitUtils.waitForClickable(driver, locator);
                ((org.openqa.selenium.JavascriptExecutor) driver)
                        .executeScript("arguments[0].scrollIntoView({block:'center'});", element);
                element.click();
                return;
            } catch (StaleElementReferenceException | ElementClickInterceptedException e) {
                if (attempt == 4) {
                    throw e;
                }
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(ie);
                }
            }
        }
    }

    protected void click(WebElement element) {
        WaitUtils.wait(driver).until(org.openqa.selenium.support.ui.ExpectedConditions.elementToBeClickable(element)).click();
    }

    protected void type(By locator, String text) {
        WebElement element = WaitUtils.waitForVisibility(driver, locator);
        element.clear();
        element.sendKeys(text);
    }

    protected void type(WebElement element, String text) {
        WaitUtils.wait(driver).until(org.openqa.selenium.support.ui.ExpectedConditions.visibilityOf(element));
        element.clear();
        element.sendKeys(text);
    }

    protected String textOf(By locator) {
        return WaitUtils.waitForVisibility(driver, locator).getText();
    }

    protected boolean isDisplayed(By locator) {
        try {
            return WaitUtils.waitForVisibility(driver, locator, 5).isDisplayed();
        } catch (Exception e) {
            return false;
        }
    }

    protected boolean isPresent(By locator) {
        return !driver.findElements(locator).isEmpty();
    }
}
