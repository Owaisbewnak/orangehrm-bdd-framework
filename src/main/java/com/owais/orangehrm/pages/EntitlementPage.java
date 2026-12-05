package com.owais.orangehrm.pages;

import com.owais.orangehrm.utils.TestContext;
import com.owais.orangehrm.utils.WaitUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Leave — Add Leave Entitlement.
 *
 * <p>Test-data setup, not a test in itself. The shared demo rotates the
 * Admin employee on every login (Duane Cross, John Doe, Isabella Howe,
 * "manda user", ...), so an entitlement added yesterday for one employee
 * never covers today's employee and the Apply page shows
 * "No Leave Types with Leave Balance". This page adds a fresh entitlement
 * for whoever is logged in <i>right now</i> — identified exactly from
 * My Info (full name + Employee Id, see MyInfoPage), never hard-coded —
 * so the Apply Leave scenario can run in the same session.</p>
 *
 * <p>Form fields, in order (OrangeHRM 5.9, Leave &gt; Entitlements &gt;
 * Add Entitlement): Employee Name (autocomplete, placeholder
 * "Type for hints..."), Leave Type (dropdown), Leave Period (dropdown,
 * e.g. "2026-01-01 - 2026-31-12"), Entitlement (days). Saving for an
 * employee who already has an entitlement for that type/period shows a
 * confirm dialog — "Existing Entitlement value ... will be updated" —
 * which this page confirms.</p>
 */
public class EntitlementPage extends BasePage {

    private static final By ENTITLEMENTS_MENU =
            By.xpath("//span[normalize-space()='Entitlements']");
    private static final By ADD_ENTITLEMENT_LINK =
            By.xpath("//a[normalize-space()='Add Entitlements']");
    // Any tag, not just h6: the heading is visible on the form, but the
    // h6 locator timed out on 2026-11-25 (openAddEntitlementPage line 63).
    private static final By ADD_HEADER =
            By.xpath("//*[normalize-space()='Add Leave Entitlement']");
    // Locators verified live on 2026-11-25 (OrangeHRM OS 5.9). The label
    // text is exactly "Employee Name" / "Leave Type" / etc. — the * is a
    // CSS required-marker, not text — so the earlier failure was not the
    // star. It was the ancestor::div locator: it never matched. Use the
    // simple locators the live check gave instead (the employee one is
    // the same //input[@placeholder='Type for hints...'] PimPage uses).
    private static final By EMPLOYEE_INPUT = By.xpath(
            "//input[@placeholder='Type for hints...']");
    private static final By LEAVE_TYPE_DROPDOWN = By.xpath(
            "//label[normalize-space()='Leave Type']/following::div[contains(@class,'oxd-select-text')][1]");
    private static final By LEAVE_PERIOD_DROPDOWN = By.xpath(
            "//label[normalize-space()='Leave Period']/following::div[contains(@class,'oxd-select-text')][1]");
    private static final By ENTITLEMENT_INPUT = By.xpath(
            "//label[normalize-space()='Entitlement']/following::input[1]");
    private static final By SAVE_BUTTON = By.cssSelector("button[type='submit']");
    private static final By DROPDOWN_OPTION = By.cssSelector("div[role='listbox'] span");
    private static final By CONFIRM_BUTTON = By.xpath("//button[normalize-space()='Confirm']");
    private static final By TOAST = By.id("oxd-toaster_1");

    public EntitlementPage(WebDriver driver) {
        super(driver);
    }

    /** Leave module &gt; Entitlements &gt; Add Entitlements. Caller must already be on the Leave module. */
    public void openAddEntitlementPage() {
        click(ENTITLEMENTS_MENU);
        WaitUtils.waitForVisibility(driver, ADD_ENTITLEMENT_LINK);
        click(ADD_ENTITLEMENT_LINK);
        WaitUtils.waitForVisibility(driver, ADD_HEADER);
    }

    /**
     * Picks the logged-in employee in the autocomplete, identified
     * exactly by the My Info identity (see MyInfoPage).
     *
     * <p>Why not the Dashboard name: it is only first + last, and the
     * demo holds several near-identical records. Live evidence
     * 2026-12-03: the Admin login displays "John Doe" but My Info
     * shows John / Mike / Doe, Employee Id 55555. Typing "John Doe"
     * here listed "John Doe", "John Mike Doe", "John Doe",
     * "John M Doe", "John Doe K" — the old exact-match pass clicked
     * the first "John Doe", a different employee, so the entitlement
     * balance landed on that record and all 4 Apply Leave scenarios
     * failed with "No Leave Types with Leave Balance". Typing the
     * Employee Id "55555" returned exactly one option,
     * "John Mike Doe", and typing "John Mike" did too. So: search by
     * Employee Id first (unambiguous), fall back to first + last with
     * an exact full-name match, and fail fast — listing the options —
     * if the exact employee cannot be identified. Never click a
     * "No Records Found" entry or a same-short-name stranger.</p>
     */
    public void selectEmployee(MyInfoPage.Identity identity) {
        if (!identity.employeeId.isBlank()) {
            type(EMPLOYEE_INPUT, identity.employeeId);
            List<WebElement> byId = pollForExactOptions(identity.fullName(), 60);
            if (byId.size() == 1) {
                clickOption(byId.get(0), identity.fullName());
                return;
            }
            if (byId.size() > 1) {
                throw new IllegalArgumentException("Employee '" + identity.fullName()
                        + "' (Id " + identity.employeeId + ") matched " + byId.size()
                        + " identical autocomplete options — cannot tell them apart");
            }
            // No exact match by Id (e.g. the Id search returned other
            // records) — fall through to the name search below.
        }
        type(EMPLOYEE_INPUT, identity.searchName());
        List<WebElement> exact = pollForExactOptions(identity.fullName(), 60);
        if (exact.size() == 1) {
            clickOption(exact.get(0), identity.fullName());
            return;
        }
        String available = lastSeenOptionTexts.stream().collect(Collectors.joining(", "));
        if (exact.size() > 1) {
            throw new IllegalArgumentException("Employee '" + identity.fullName()
                    + "' (Id " + identity.employeeId + ") matched " + exact.size()
                    + " identical autocomplete options — cannot tell them apart, options were: "
                    + available);
        }
        throw new IllegalArgumentException(
                "Employee '" + identity.fullName() + "' (Id " + identity.employeeId
                        + ") not found in autocomplete, options were: " + available);
    }

    // Real option texts from the most recent poll, for error messages.
    private List<String> lastSeenOptionTexts = List.of();

    /**
     * Polls the autocomplete until the exact employee option appears,
     * instead of snapshotting the dropdown once. The dropdown first
     * shows a "Searching...." placeholder span while the employee
     * search runs, and a visibility-of-all wait returns on that
     * placeholder before the real options arrive — the same race
     * that failed PIM Search on 2026-12-04 (live check: real option
     * ~3s after typing). A snapshot here found no exact match and
     * failed the Leave setup even though the employee was about to
     * appear. This polls for up to {@code seconds}, ignoring the
     * placeholder, and returns every displayed option whose text
     * exactly matches {@code fullName} (usually one). A displayed
     * "No Records Found" entry ends the poll early — that query
     * will never produce the employee.
     */
    private List<WebElement> pollForExactOptions(String fullName, int seconds) {
        long deadline = System.currentTimeMillis() + seconds * 1000L;
        while (System.currentTimeMillis() < deadline) {
            List<WebElement> exact = new java.util.ArrayList<>();
            List<String> seen = new java.util.ArrayList<>();
            boolean noRecords = false;
            for (WebElement option : driver.findElements(DROPDOWN_OPTION)) {
                try {
                    if (!option.isDisplayed()) {
                        continue;
                    }
                    String text = option.getText().trim();
                    if (text.startsWith("Searching")) {
                        continue; // placeholder, real options not here yet
                    }
                    seen.add(text);
                    if (text.equalsIgnoreCase(fullName)) {
                        exact.add(option);
                    }
                    if (text.equalsIgnoreCase("No Records Found")) {
                        noRecords = true;
                    }
                } catch (org.openqa.selenium.StaleElementReferenceException stale) {
                    // Dropdown re-rendered; next poll re-finds options.
                }
            }
            lastSeenOptionTexts = seen;
            if (!exact.isEmpty() || noRecords) {
                return exact;
            }
            sleepQuietly(500);
        }
        return List.of();
    }

    /** Clicks a polled option, re-polling once if it went stale. */
    private void clickOption(WebElement option, String fullName) {
        try {
            option.click();
        } catch (org.openqa.selenium.StaleElementReferenceException stale) {
            List<WebElement> again = pollForExactOptions(fullName, 10);
            if (again.size() == 1) {
                again.get(0).click();
                return;
            }
            throw stale;
        }
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Clicks a dropdown and picks the option by its exact visible text. */
    public void selectFromDropdown(By dropdown, String value) {
        click(dropdown);
        // Wait for the exact option, don't snapshot the list once:
        // a snapshot can catch only the placeholder while the real
        // options are still rendering (2026-12-04 snapshot races).
        By option = By.xpath("//div[@role='listbox']//span[normalize-space()='" + value + "']");
        try {
            WaitUtils.waitForVisibility(driver, option, 30);
        } catch (Exception timeout) {
            throw new IllegalArgumentException("Option not found in dropdown: " + value);
        }
        click(option);
    }

    /**
     * Leave Period for the current year. The demo renders the same period
     * in two date formats: "2026-01-01 - 2026-31-12" (live check,
     * 2026-12-03) and "01-01-2026 - 31-12-2026" (Owais's 2026-12-02 run,
     * whose exception listed options in dd-MM-yyyy). Match the current
     * year in either format instead of only the yyyy-first prefix.
     */
    public void selectLeavePeriodForCurrentYear() {
        int year = LocalDate.now().getYear();
        click(LEAVE_PERIOD_DROPDOWN);
        String yearFirst = year + "-01-01";
        String dayFirst = "01-01-" + year;
        // Poll for the matching period instead of snapshotting the
        // option list once (2026-12-04 snapshot races).
        long deadline = System.currentTimeMillis() + 30_000;
        List<String> seen = List.of();
        while (System.currentTimeMillis() < deadline) {
            List<String> current = new java.util.ArrayList<>();
            for (WebElement option : driver.findElements(DROPDOWN_OPTION)) {
                try {
                    if (!option.isDisplayed()) {
                        continue;
                    }
                    String text = option.getText().trim().replaceAll("\\s+", " ");
                    current.add(text);
                    if (text.startsWith(yearFirst) || text.startsWith(dayFirst)
                            || text.contains(yearFirst) || text.contains(dayFirst)) {
                        option.click();
                        return;
                    }
                } catch (org.openqa.selenium.StaleElementReferenceException stale) {
                    // Dropdown re-rendered; next poll re-finds options.
                }
            }
            seen = current;
            sleepQuietly(500);
        }
        throw new IllegalArgumentException(
                "Leave period for " + year + " not found, options were: "
                        + seen.stream().collect(Collectors.joining(", ")));
    }

    /** Clicks Confirm if the "Existing Entitlement ... will be updated" dialog appears; otherwise does nothing. */
    public void handleConfirmIfPresent() {
        try {
            WebElement confirm = WaitUtils.waitForVisibility(driver, CONFIRM_BUTTON, 5);
            confirm.click();
        } catch (Exception e) {
            // No confirm dialog — first entitlement for this employee / type / period.
        }
    }

    /**
     * Full setup in one call: open the form, fill it for the given employee,
     * save, confirm an update if asked, and stash the success toast.
     */
    public void addEntitlement(MyInfoPage.Identity identity, String leaveType, int days) {
        openAddEntitlementPage();
        selectEmployee(identity);
        selectFromDropdown(LEAVE_TYPE_DROPDOWN, leaveType);
        selectLeavePeriodForCurrentYear();
        type(ENTITLEMENT_INPUT, String.valueOf(days));
        // Clear any old toast first: if the save below produces no toast,
        // the step's assertion must see null, not a stale value.
        TestContext.remove("entitlementToast");
        click(SAVE_BUTTON);
        handleConfirmIfPresent();
        // The success toast auto-dismisses in a few seconds, so capture it now.
        try {
            TestContext.put("entitlementToast", textOf(TOAST));
        } catch (Exception e) {
            // No toast — the step's assertion will report it.
        }
    }
}
