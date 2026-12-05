package com.owais.orangehrm.pages;

import com.owais.orangehrm.utils.WaitUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;


/**
 * My Info — the logged-in employee's own Personal Details.
 *
 * <p>Used by the Leave entitlement setup to identify the logged-in
 * employee exactly. The Dashboard top-right name is only the short
 * form (first + last) and is NOT a unique identifier on the shared
 * demo: a live check on 2026-12-03 showed the Admin login displaying
 * "John Doe" while My Info shows First "John", Middle "Mike", Last
 * "Doe", Employee Id 55555 (empNumber 7) — and the entitlement
 * autocomplete for "John Doe" listed two different "John Doe" records
 * plus "John Mike Doe". Matching the entitlement to the Dashboard
 * short name picked a wrong "John Doe" record, the balance landed on
 * that other employee, and every Apply Leave scenario failed with
 * "No Leave Types with Leave Balance". My Info gives the exact
 * identity (full name + Employee Id) the setup must use instead.</p>
 */
public class MyInfoPage extends BasePage {

    private static final By MY_INFO_MENU = By.xpath("//span[normalize-space()='My Info']");
    private static final By PERSONAL_DETAILS_HEADER = By.xpath("//h6[text()='Personal Details']");
    // The three name inputs, by their placeholder attributes (verified
    // live 2026-12-04: "First Name" / "Middle Name" / "Last Name").
    // The previous locator matched the label text exactly
    // (normalize-space()='Employee Full Name'), but the live label
    // carries a required-field asterisk, so the exact match found
    // nothing and the wait timed out — the 2026-12-03 Leave x4
    // failure (MyInfoPage.readLoggedInIdentity, 30s TimeoutException).
    private static final By FIRST_NAME_INPUT = By.xpath("//input[@placeholder='First Name']");
    private static final By MIDDLE_NAME_INPUT = By.xpath("//input[@placeholder='Middle Name']");
    private static final By LAST_NAME_INPUT = By.xpath("//input[@placeholder='Last Name']");
    // contains(), not exact: label text may carry a required asterisk.
    private static final By EMPLOYEE_ID_INPUT = By.xpath(
            "//label[contains(normalize-space(),'Employee Id')]/following::input[1]");

    public MyInfoPage(WebDriver driver) {
        super(driver);
    }

    /** Exact identity of the logged-in employee, as shown on My Info. */
    public static final class Identity {
        public final String firstName;
        public final String middleName;
        public final String lastName;
        public final String employeeId;

        Identity(String firstName, String middleName, String lastName, String employeeId) {
            this.firstName = firstName;
            this.middleName = middleName;
            this.lastName = lastName;
            this.employeeId = employeeId;
        }

        /** First + Middle + Last, skipping a blank middle name. */
        public String fullName() {
            return (firstName + " " + middleName + " " + lastName).trim().replaceAll("\\s+", " ");
        }

        /** First + Last — the text the autocomplete search matches on. */
        public String searchName() {
            return (firstName + " " + lastName).trim().replaceAll("\\s+", " ");
        }
    }

    /** Opens My Info and reads the logged-in employee's exact identity. */
    public Identity readLoggedInIdentity() {
        click(MY_INFO_MENU);
        WaitUtils.waitForVisibility(driver, PERSONAL_DETAILS_HEADER);
        // The form renders before its data arrives: inputs are visible
        // but still empty while the employee record loads (live check
        // 2026-12-04: heading + spinner first, fields populate after).
        // Reading values immediately returned all-empty identity and
        // failed Leave x4 on 2026-12-04. Wait until the record has
        // actually populated the form. First + last name are the
        // completeness gate; the Employee Id is read as-is afterwards
        // (it may legitimately be blank, and EntitlementPage falls
        // back to a name search then) — waiting for a non-empty Id
        // would time out on a blank-Id employee.
        WaitUtils.waitForNonEmptyValue(driver, FIRST_NAME_INPUT, 60);
        WaitUtils.waitForNonEmptyValue(driver, LAST_NAME_INPUT, 60);
        String first = valueOf(WaitUtils.waitForVisibility(driver, FIRST_NAME_INPUT, 60));
        String middle = valueOf(WaitUtils.waitForVisibility(driver, MIDDLE_NAME_INPUT, 60));
        String last = valueOf(WaitUtils.waitForVisibility(driver, LAST_NAME_INPUT, 60));
        String employeeId = valueOf(WaitUtils.waitForVisibility(driver, EMPLOYEE_ID_INPUT, 60));
        if (first.isBlank() || last.isBlank()) {
            throw new IllegalStateException("My Info identity incomplete: first='" + first
                    + "', middle='" + middle + "', last='" + last + "', id='" + employeeId + "'");
        }
        return new Identity(first, middle, last, employeeId);
    }

    private String valueOf(WebElement input) {
        String value = input.getAttribute("value");
        return value == null ? "" : value.trim();
    }
}
