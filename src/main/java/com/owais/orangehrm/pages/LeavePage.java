package com.owais.orangehrm.pages;

import com.owais.orangehrm.utils.TestContext;
import com.owais.orangehrm.utils.WaitUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

import java.util.List;

/** Leave — Apply Leave form and its validation. */
public class LeavePage extends BasePage {

    private static final By APPLY_TAB = By.xpath("//a[text()='Apply']");
    private static final By LEAVE_LIST_TAB = By.xpath("//a[text()='Leave List']");
    private static final By LEAVE_TYPE_DROPDOWN = By.xpath("(//div[contains(@class,'oxd-select-text-input')])[1]");
    private static final By DROPDOWN_OPTION = By.cssSelector("div[role='listbox'] span");
    private static final By DATE_INPUTS = By.xpath("//input[@placeholder='yyyy-dd-mm']");
    private static final By COMMENT = By.tagName("textarea");
    private static final By APPLY_BUTTON = By.cssSelector("button[type='submit']");
    private static final By TOAST = By.id("oxd-toaster_1");
    private static final By FIELD_ERROR = By.cssSelector(".oxd-input-field-error-message");
    private static final By LEAVE_LIST_HEADER = By.xpath("//h5[text()='Leave List']");

    public LeavePage(WebDriver driver) {
        super(driver);
    }

    /**
     * Leave List header, waited for with the full explicit wait (30s).
     * Same fix as DashboardPage on 2026-11-25: the old 5s check in
     * BasePage.isDisplayed() failed in CI Run #1 ("Leave List was not
     * displayed") even though the page was still loading.
     */
    public boolean isLeaveListDisplayed() {
        try {
            WaitUtils.waitForVisibility(driver, LEAVE_LIST_HEADER);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Go to the Leave List from inside the Leave module via the top-menu
     * "Leave List" tab. Do NOT use DashboardPage.goToLeave() here: after
     * the entitlement setup the browser is already on a "/leave/" page
     * (Entitlements), so goToLeave()'s wait for the URL to contain
     * "/leave/" passes instantly and its left-menu click does not leave
     * the Entitlements page — all 4 Leave scenarios failed at this step
     * in the 2026-11-27 local run (5/17) with the Entitlements page
     * still showing in every failure screenshot.
     */
    public void openLeaveList() {
        click(LEAVE_LIST_TAB);
        WaitUtils.waitForVisibility(driver, LEAVE_LIST_HEADER);
    }

    public void openApplyTab() {
        click(APPLY_TAB);
        WaitUtils.waitForVisibility(driver, LEAVE_TYPE_DROPDOWN);
    }

    /**
     * Whether the Apply form offers this leave type — i.e. the
     * logged-in employee actually has balance for it. When there is
     * no balance the page shows "No Leave Types with Leave Balance"
     * and the dropdown is not usable, so check that message first
     * instead of timing out on a click. Used by the entitlement
     * Given step to verify the setup landed on the right employee
     * before the scenario proceeds (2026-12-03: the entitlement had
     * gone to a same-short-name record and all 4 Leave scenarios
     * failed later at selectLeaveType with no such check).
     */
    public boolean isLeaveTypeAvailable(String leaveType) {
        if (isPresent(By.xpath("//*[contains(text(),'No Leave Types with Leave Balance')]"))) {
            return false;
        }
        try {
            WaitUtils.waitForClickable(driver, LEAVE_TYPE_DROPDOWN).click();
        } catch (Exception e) {
            return false;
        }
        // Poll for the exact option instead of snapshotting the
        // dropdown once: the leave types are fetched when the Apply
        // form loads, so a snapshot can catch only the placeholder
        // and report a false "not available" (same snapshot class as
        // the 2026-12-04 autocomplete races).
        long deadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < deadline) {
            if (isPresent(By.xpath("//*[contains(text(),'No Leave Types with Leave Balance')]"))) {
                return false;
            }
            for (WebElement option : driver.findElements(DROPDOWN_OPTION)) {
                try {
                    if (option.isDisplayed()
                            && option.getText().trim().equalsIgnoreCase(leaveType)) {
                        return true;
                    }
                } catch (org.openqa.selenium.StaleElementReferenceException stale) {
                    // Dropdown re-rendered; next poll re-finds options.
                }
            }
            sleepQuietly(500);
        }
        return false;
    }

    public void selectLeaveType(String leaveType) {
        click(LEAVE_TYPE_DROPDOWN);
        // Click by locator, not by a WebElement held from a snapshot —
        // the dropdown re-renders and a held element goes stale. Wait
        // for the exact option to appear instead of snapshotting the
        // option list once (see isLeaveTypeAvailable).
        By option = By.xpath("//div[@role='listbox']//span[normalize-space()='" + leaveType + "']");
        try {
            WaitUtils.waitForVisibility(driver, option, 30);
        } catch (Exception timeout) {
            // List what WAS in the dropdown, so the CI log shows whether
            // it was empty, Personal-only, or something else entirely.
            // In CI Run #2 the Vacation case failed here with no such list.
            String available = driver.findElements(DROPDOWN_OPTION).stream()
                    .map(WebElement::getText)
                    .collect(java.util.stream.Collectors.joining(", "));
            throw new IllegalArgumentException(
                    "Leave type not found in dropdown: " + leaveType
                            + " (available: " + available + ")");
        }
        click(option);
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Dates in yyyy-dd-MM — the demo site's format (see the "2026-31-12"
     *  date on Leave List, and the yyyy-dd-mm placeholder). E.g. 1 Dec 2026
     *  is "2026-01-12". First input = From, second = To. */
    public void setDates(String fromDate, String toDate) {
        List<WebElement> inputs = WaitUtils.waitForAllVisible(driver, DATE_INPUTS);
        setDate(inputs.get(0), fromDate);
        setDate(inputs.get(1), toDate);
    }

    /** clear() does not clear OrangeHRM's masked date inputs — the old
     *  value stays and sendKeys appends to it, giving e.g.
     *  "2026-12-012026-12-04" in the To field. Select-all + Delete first. */
    private void setDate(WebElement input, String date) {
        input.click();
        input.sendKeys(Keys.chord(Keys.CONTROL, "a"));
        input.sendKeys(Keys.DELETE);
        input.sendKeys(date);
        input.sendKeys(Keys.TAB);
    }

    public void enterComment(String comment) {
        type(COMMENT, comment);
    }

    public void submit() {
        click(APPLY_BUTTON);
    }

    public void applyLeave(String leaveType, String fromDate, String toDate, String comment) {
        selectLeaveType(leaveType);
        setDates(fromDate, toDate);
        enterComment(comment);
        // Clear any old toast first, for the same reason as EntitlementPage.
        TestContext.remove("toastText");
        submit();
        // The success toast auto-dismisses in a few seconds, so capture
        // it now and stash it for the Then step. Poll briefly for it:
        // on a successful submit the app navigates to the Leave List
        // and the toast can render late or not at all in headless CI
        // (Run #3, 2026-12-05: two bookings succeeded on retry
        // attempt 7 but no toast was captured in 30s, failing the
        // Then step). A missing toast is NOT proof of failure — the
        // retry loop verifies the booking in the Leave List instead.
        try {
            String text = WaitUtils.waitForVisibility(driver, TOAST, 10).getText();
            if (text != null && !text.isBlank()) {
                TestContext.put("toastText", text);
            }
        } catch (Exception e) {
            // No toast within 10s (validation error, or a success
            // whose toast never rendered) — handled by the caller.
        }
    }

    /**
     * Verifies a booking really exists: opens the Leave List and
     * polls for a row showing this leave type starting on fromDate
     * (dates display as yyyy-dd-mm, same format the form accepts).
     * This is the deterministic success check the toast cannot be:
     * toasts auto-dismiss and, in CI Run #3, twice never rendered
     * for bookings that had actually been created.
     */
    public boolean isLeaveBooked(String leaveType, String fromDate) {
        openLeaveList();
        long deadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < deadline) {
            for (WebElement row : driver.findElements(
                    By.xpath("//div[contains(@class,'oxd-table-row')]"))) {
                try {
                    String text = row.getText();
                    if (text.contains(leaveType) && text.contains(fromDate)) {
                        return true;
                    }
                } catch (org.openqa.selenium.StaleElementReferenceException stale) {
                    // Table re-rendered; next poll re-finds rows.
                }
            }
            sleepQuietly(500);
        }
        return false;
    }

    public String getToastText() {
        return textOf(TOAST);
    }

    /**
     * Best-effort wait for the previous toast to go away before a retry
     * submits again (see LeaveSteps.iApplyForLeave). Without this, the
     * retry's toast capture can read the STALE "Failed to Submit" toast
     * from the first attempt — it is still on screen when the second
     * submit happens — and the step would keep shifting dates even
     * though the retry actually succeeded. Six seconds is enough: the
     * toast auto-dismisses in a few seconds, and if it is already gone
     * (or was never there) this returns immediately.
     */
    public void waitForToastToClear() {
        try {
            WaitUtils.wait(driver, 6).until(
                    ExpectedConditions.invisibilityOfElementLocated(TOAST));
        } catch (Exception e) {
            // Toast still showing after 6s — proceed anyway; the retry's
            // own submit replaces it, and the Then step reads the result.
        }
    }

    /** Inline validation message, e.g. "To date should be after From date". */
    public String getFieldErrorText() {
        try {
            return WaitUtils.waitForVisibility(driver, FIELD_ERROR, 5).getText();
        } catch (Exception e) {
            return null;
        }
    }
}
