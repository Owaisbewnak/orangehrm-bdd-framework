package com.owais.orangehrm.pages;

import com.owais.orangehrm.utils.TestContext;
import com.owais.orangehrm.utils.WaitUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.util.List;

/** PIM — employee list, Add Employee, and employee search. */
public class PimPage extends BasePage {

    private static final By ADD_BUTTON = By.xpath("//button[normalize-space()='Add']");
    private static final By FIRST_NAME = By.name("firstName");
    private static final By MIDDLE_NAME = By.name("middleName");
    private static final By LAST_NAME = By.name("lastName");
    private static final By SAVE_BUTTON = By.cssSelector("button[type='submit']");
    private static final By PERSONAL_DETAILS_HEADER = By.xpath("//h6[text()='Personal Details']");
    private static final By TOAST = By.id("oxd-toaster_1");
    private static final By SEARCH_NAME_INPUT = By.xpath("//input[@placeholder='Type for hints...']");
    private static final By SEARCH_BUTTON = By.cssSelector("button[type='submit']");
    private static final By AUTOCOMPLETE_OPTION = By.cssSelector("div[role='listbox'] span");
    private static final By RECORDS_FOUND = By.xpath("//span[contains(text(),'Record Found') or contains(text(),'Records Found')]");
    // Matches "(N) Records Found", "(1) Record Found" (singular — the site
    // uses the singular for exactly one result) and "No Records Found".
    private static final By RECORDS_FOUND_OR_NONE = By.xpath("//span[contains(text(),'Record Found') or contains(text(),'Records Found') or text()='No Records Found']");
    private static final By NO_RECORDS = By.xpath("//span[text()='No Records Found']");
    private static final By TABLE_ROWS = By.cssSelector(".oxd-table-body .oxd-table-card");

    public PimPage(WebDriver driver) {
        super(driver);
    }

    public boolean isEmployeeListDisplayed() {
        // Wait, don't just check: the old immediate isDisplayed() raced
        // the page render and failed "PIM employee list was not
        // displayed" on 2026-12-03 while the demo was still loading
        // the list (live check 2026-12-04: heading in ~1.1s on a
        // responsive demo, far slower on a stalled one).
        try {
            WaitUtils.waitForVisibility(driver, By.xpath("//h5[text()='Employee Information']"), 60);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public void clickAddEmployee() {
        click(ADD_BUTTON);
        WaitUtils.waitForVisibility(driver, FIRST_NAME);
    }

    public void addEmployee(String firstName, String middleName, String lastName) {
        type(FIRST_NAME, firstName);
        if (middleName != null && !middleName.isBlank()) {
            type(MIDDLE_NAME, middleName);
        }
        type(LAST_NAME, lastName);
        click(SAVE_BUTTON);
        // The success toast auto-dismisses in a few seconds, so capture it
        // now and stash it for the Then step — before waiting for the next page.
        try {
            TestContext.put("toastText", textOf(TOAST));
        } catch (Exception e) {
            // Toast already gone; the Personal Details check below still validates the save.
        }
        // Save lands on the new employee's Personal Details page. Wait
        // 60s, not the default 30s: the 2026-12-02 failure screenshot
        // shows the loading spinner still spinning on the Add Employee
        // page when the 30s wait expired — the demo's save/navigation
        // simply took longer than 30s that day (same slow-save pattern
        // as CI Run #2). The toast capture above already ran, so this
        // wait only covers the page transition.
        WaitUtils.waitForVisibility(driver, PERSONAL_DETAILS_HEADER, 60);
    }

    /** Toast title+message, e.g. "Success / Successfully Saved". */
    public String getToastText() {
        return textOf(TOAST);
    }

    public boolean isPersonalDetailsDisplayed() {
        return isDisplayed(PERSONAL_DETAILS_HEADER);
    }

    /** Searches by full name and picks the autocomplete suggestion. */
    public void searchEmployeeByName(String fullName) {
        type(SEARCH_NAME_INPUT, fullName);
        // Poll for the EXACT option, don't snapshot the dropdown:
        // it first shows a "Searching...." placeholder span, and a
        // visibility-of-all wait returns on that placeholder before
        // the real options arrive (live check 2026-12-04: real
        // option ~3s after typing). The old snapshot found no exact
        // match and clicked Search mid-autocomplete.
        WebElement exactOption = null;
        long deadline = System.currentTimeMillis() + 60_000;
        while (System.currentTimeMillis() < deadline && exactOption == null) {
            for (WebElement option : driver.findElements(AUTOCOMPLETE_OPTION)) {
                try {
                    if (option.isDisplayed() && option.getText().trim().equalsIgnoreCase(fullName)) {
                        exactOption = option;
                        break;
                    }
                } catch (org.openqa.selenium.StaleElementReferenceException stale) {
                    // Dropdown re-rendered; next poll re-finds options.
                }
            }
            if (exactOption == null) {
                sleep(500);
            }
        }
        if (exactOption != null) {
            exactOption.click();
        }
        click(SEARCH_BUTTON);
        waitForSearchResults();
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Same search without relying on autocomplete (used for names that don't exist). */
    public void searchEmployeeByNameNoAutocomplete(String name) {
        type(SEARCH_NAME_INPUT, name);
        click(SEARCH_BUTTON);
        waitForSearchResults();
    }

    /**
     * Waits for the search results to render. Two lessons baked in:
     * (1) 60s, not 30s — on 2026-12-02 the render took longer than 30s
     * (281 demo records that day) while the same search live on
     * 2026-12-03 returned in under 1s with 151 records; the wait covers
     * demo-load variance. (2) ANY displayed records span counts —
     * visibilityOfElementLocated checks only the first match, and the
     * 2026-12-03 "Search for an existing employee" failure screenshot
     * shows "(1) Record Found" on screen while that wait timed out.
     */
    private void waitForSearchResults() {
        try {
            WaitUtils.waitForAnyVisible(driver, RECORDS_FOUND_OR_NONE, 60);
        } catch (org.openqa.selenium.TimeoutException firstTimeout) {
            // One re-submit: the demo's search request intermittently
            // stalls past 60s (local runs 2026-12-03/04/05 and CI
            // Run #3 all hit this while manual searches returned in
            // 1-2s). A second Search click re-issues the request
            // instead of failing the scenario on one stalled call.
            click(SEARCH_BUTTON);
            WaitUtils.waitForAnyVisible(driver, RECORDS_FOUND_OR_NONE, 60);
        }
    }

    public String getRecordsFoundText() {
        if (isDisplayed(NO_RECORDS)) {
            return "No Records Found";
        }
        // Any displayed match, for the same first-match reason as
        // waitForSearchResults().
        return WaitUtils.waitForAnyVisible(driver, RECORDS_FOUND, 60).getText();
    }

    public boolean isEmployeeInResults(String fullName) {
        if (isDisplayed(NO_RECORDS)) {
            return false;
        }
        List<WebElement> rows = driver.findElements(TABLE_ROWS);
        for (WebElement row : rows) {
            // Row text joins the table cells with line breaks
            // ("John Mike" / "Doe" are separate cells), so normalise all
            // whitespace to single spaces before matching the full name.
            if (row.getText().replaceAll("\\s+", " ").contains(fullName)) {
                return true;
            }
        }
        return false;
    }
}
