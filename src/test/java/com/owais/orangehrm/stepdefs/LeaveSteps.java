package com.owais.orangehrm.stepdefs;

import com.owais.orangehrm.config.ConfigReader;
import com.owais.orangehrm.config.DriverManager;
import com.owais.orangehrm.pages.DashboardPage;
import com.owais.orangehrm.pages.EntitlementPage;
import com.owais.orangehrm.pages.LeavePage;
import com.owais.orangehrm.pages.MyInfoPage;
import com.owais.orangehrm.utils.TestContext;
import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.testng.Assert;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public class LeaveSteps {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-dd-MM");

    private DashboardPage dashboardPage() {
        return new DashboardPage(DriverManager.getDriver());
    }

    private LeavePage leavePage() {
        return new LeavePage(DriverManager.getDriver());
    }

    private EntitlementPage entitlementPage() {
        return new EntitlementPage(DriverManager.getDriver());
    }

    private MyInfoPage myInfoPage() {
        return new MyInfoPage(DriverManager.getDriver());
    }

    /**
     * Test-data setup for the Apply Leave scenarios. Identifies the
     * logged-in employee exactly from My Info (full name + Employee
     * Id — the Dashboard short name is ambiguous on this demo, see
     * MyInfoPage) and adds a fresh entitlement for that employee, so
     * the Apply page has a leave type with balance. Then it verifies
     * the Apply form really offers the leave type, so a setup that
     * landed on the wrong employee fails here with a clear message
     * instead of later inside selectLeaveType. Runs in the same
     * browser session, just before the Apply steps.
     */
    @Given("the logged-in employee has a {string} leave entitlement")
    public void theLoggedInEmployeeHasALeaveEntitlement(String leaveType) {
        MyInfoPage.Identity identity = myInfoPage().readLoggedInIdentity();
        dashboardPage().goToLeave();
        int days = ConfigReader.getInt("leave.entitlementDays", 10);
        entitlementPage().addEntitlement(identity, leaveType, days);
        String toast = TestContext.getString("entitlementToast");
        Assert.assertNotNull(toast,
                "No success toast was captured after adding the leave entitlement for "
                        + identity.fullName() + " (Id " + identity.employeeId + ")");
        Assert.assertTrue(toast.contains("Successfully Saved"),
                "Entitlement toast was '" + toast + "', expected 'Successfully Saved'");
        leavePage().openApplyTab();
        Assert.assertTrue(leavePage().isLeaveTypeAvailable(leaveType),
                "Apply Leave does not offer '" + leaveType + "' for " + identity.fullName()
                        + " (Id " + identity.employeeId + ") after adding the entitlement"
                        + " — the balance did not land on the logged-in employee");
    }

    private String dateDaysFromToday(int days) {
        return LocalDate.now().plusDays(days).format(DATE_FORMAT);
    }

    @When("I navigate to the Leave module")
    public void iNavigateToTheLeaveModule() {
        // Top-menu "Leave List" tab, not the left-menu goToLeave() — see
        // LeavePage.openLeaveList(): goToLeave() is a no-op when the
        // browser is already on an Entitlements ("/leave/") page.
        leavePage().openLeaveList();
        Assert.assertTrue(leavePage().isLeaveListDisplayed(), "Leave List was not displayed");
    }

    /**
     * Applies leave, retrying on free dates if the demo rejects the
     * booking as an overlap ("Warning — Failed to Submit").
     *
     * <p>Why this exists: the Leave windows are computed from today
     * (7–10, 14–16, 21–23 days out), so every run books slightly
     * different dates that share days with the previous run's
     * bookings. The overlap only bites when the demo's rotating Admin
     * login lands on the same employee who booked that window before,
     * which made Leave pass or fail by luck: a same-day re-run failed
     * on 2026-11-29, and a green local run in the morning could still
     * fail in CI the same afternoon because CI re-books the identical
     * windows against the same demo state.</p>
     *
     * <p>How the retry works: try the planned window first. If the
     * site rejects it as an overlap, step the whole window forward
     * by its own length + 1 day (so the new window starts the day
     * after the rejected one ends) and try again, up to 6 forward
     * windows. If December runs out of forward windows — the
     * entitlement covers the current leave period only
     * (EntitlementPage.selectLeavePeriodForCurrentYear), so no
     * booking may end after 31 Dec — scan the rest of the month
     * from 2 days out, skipping windows already tried. A window
     * that would end after 31 Dec is shortened to end on 31 Dec
     * instead of being dropped. The first version of this retry
     * (2026-12-01) stepped 7 days at a time, which left the
     * Vacation window (21–23 days out) with only ONE attempt inside
     * December; the length+1 step gives every window at least 3
     * December attempts, and the scan covers the gaps between
     * earlier bookings. A rejected attempt consumes no leave
     * balance, and a retried booking is never longer than the
     * planned one, so the entitlement set up by the Given step
     * still covers it.</p>
     *
     * <p>Only an overlap rejection retries. The To-before-From
     * scenario (toDays &lt; fromDays) applies exactly as written and
     * produces a field error, not a toast, so it never retries; any
     * other toast (or no toast) also returns immediately and the
     * Then step judges it. If every candidate window is rejected,
     * the step ends with the last "Failed to Submit" toast in
     * TestContext and the Then step fails honestly.</p>
     */
    @And("I apply for {string} leave from {int} days from today to {int} days from today")
    public void iApplyForLeave(String leaveType, int fromDays, int toDays) {
        leavePage().openApplyTab();
        if (toDays < fromDays) {
            // To-before-From validation scenario: apply exactly as
            // written, once — it must produce the field error.
            leavePage().applyLeave(leaveType, dateDaysFromToday(fromDays),
                    dateDaysFromToday(toDays), "Automation test leave — " + leaveType);
            return;
        }
        int lengthDays = toDays - fromDays;
        int shiftDays = lengthDays + 1;
        LocalDate today = LocalDate.now();
        int dec31Offset = (int) ChronoUnit.DAYS.between(today,
                LocalDate.of(today.getYear(), 12, 31));
        // Candidate From offsets, in try order: the planned window,
        // then forward steps past each rejection, then a scan of the
        // remaining month from 2 days out (2, not 0/1, so a window
        // can never start today or in the past on the demo server).
        List<Integer> candidateFroms = new ArrayList<>();
        for (int step = 0; step < 6; step++) {
            int from = fromDays + step * shiftDays;
            if (from <= dec31Offset && !candidateFroms.contains(from)) {
                candidateFroms.add(from);
            }
        }
        for (int from = 2; from <= dec31Offset; from += shiftDays) {
            if (!candidateFroms.contains(from)) {
                candidateFroms.add(from);
            }
        }
        int attempt = 0;
        for (int from : candidateFroms) {
            if (attempt >= 10) {
                break;
            }
            // Shorten a window that would end after 31 Dec instead
            // of dropping it (e.g. 29–31 days out on 2 Dec ends on
            // 31 Dec exactly; later in December the cap keeps the
            // last attempt inside the leave period).
            int to = Math.min(from + lengthDays, dec31Offset);
            if (attempt > 0) {
                // Let the previous "Failed to Submit" toast dismiss, so
                // this attempt's capture cannot read it as its own result.
                leavePage().waitForToastToClear();
            }
            leavePage().applyLeave(leaveType, dateDaysFromToday(from),
                    dateDaysFromToday(to), "Automation test leave — " + leaveType);
            attempt++;
            String toast = TestContext.getString("toastText");
            if (toast == null) {
                // No toast captured. That is not proof of failure:
                // in CI Run #3 (2026-12-05) two bookings succeeded
                // on retry attempt 7 with no toast rendered, and the
                // old code printed "booked" yet failed the Then
                // step. Verify the booking itself in the Leave List.
                if (leavePage().isLeaveBooked(leaveType, dateDaysFromToday(from))) {
                    TestContext.put("toastText", "Successfully Saved");
                    System.out.println("Leave overlap retry: '" + leaveType
                            + "' booked " + dateDaysFromToday(from) + " to "
                            + dateDaysFromToday(to) + " on attempt " + attempt
                            + " (verified in Leave List; success toast not captured)");
                    return;
                }
                System.out.println("Leave overlap retry: '" + leaveType
                        + "' window " + dateDaysFromToday(from) + " to "
                        + dateDaysFromToday(to)
                        + " produced no toast and no booking, trying the next window (attempt "
                        + attempt + ")");
                // Back to the Apply tab for the next attempt.
                leavePage().openApplyTab();
                continue;
            }
            if (!toast.contains("Failed to Submit")) {
                if (attempt > 1) {
                    System.out.println("Leave overlap retry: '" + leaveType
                            + "' booked " + dateDaysFromToday(from) + " to "
                            + dateDaysFromToday(to) + " on attempt " + attempt
                            + " (earlier window overlapped an existing booking)");
                }
                return;
            }
            System.out.println("Leave overlap retry: '" + leaveType + "' window "
                    + dateDaysFromToday(from) + " to " + dateDaysFromToday(to)
                    + " rejected as overlap, trying the next free window (attempt "
                    + attempt + ")");
        }
    }

    @Then("the leave should be applied successfully")
    public void theLeaveShouldBeAppliedSuccessfully() {
        String toast = TestContext.getString("toastText");
        Assert.assertNotNull(toast, "No success toast was captured after applying leave");
        Assert.assertTrue(toast.contains("Successfully Saved"),
                "Toast was '" + toast + "', expected 'Successfully Saved'");
    }

    @Then("I should see a leave validation error containing {string}")
    public void iShouldSeeALeaveValidationErrorContaining(String expectedText) {
        String error = leavePage().getFieldErrorText();
        Assert.assertNotNull(error, "No inline validation error was shown on the leave form");
        Assert.assertTrue(error.toLowerCase().contains(expectedText.toLowerCase()),
                "Validation error was '" + error + "', expected it to contain '" + expectedText + "'");
    }
}
