@regression
Feature: Leave — Apply for Leave
  As an employee I want to apply for leave
  So that my time off is recorded and approved

  Background:
    Given I am logged in as the Admin user

  # Back in @smoke (2026-11-25): the scenario now sets up its own data first.
  # The Given step adds a CAN - Personal entitlement for whoever is logged
  # in right now (name read from the Dashboard, never hard-coded), because
  # the shared demo rotates the Admin employee on every login (Duane Cross,
  # John Doe, Isabella Howe, "manda user", ...) and an entitlement added
  # yesterday never covers today's employee.
  @smoke
  Scenario: Apply for leave with valid dates
    Given the logged-in employee has a "CAN - Personal" leave entitlement
    When I navigate to the Leave module
    And I apply for "CAN - Personal" leave from 7 days from today to 10 days from today
    Then the leave should be applied successfully

  Scenario: Apply for leave with To date before From date
    Given the logged-in employee has a "CAN - Personal" leave entitlement
    When I navigate to the Leave module
    And I apply for "CAN - Personal" leave from 10 days from today to 7 days from today
    Then I should see a leave validation error containing "after"

  # Dates are 14-16 days out, not 7-9: the smoke scenario already applies
  # Personal leave 7-10 days out, and in CI Run #2 the Outline Personal
  # case (7-9) was rejected with "Warning — Failed to Submit" — the dates
  # overlap the smoke leave for the same employee. 14-16 cannot overlap it.
  # Each example also has its OWN date window (2026-11-29): both examples
  # used to share 14-16, so the second one tried to book the exact same
  # dates as the first and the site rejected the overlap with
  # "Failed to Submit" — one Outline passed, one failed, in both the
  # 2026-11-28 (12/17) and 2026-11-29 (14/17) local runs.
  Scenario Outline: Apply for different leave types
    Given the logged-in employee has a "<leaveType>" leave entitlement
    When I navigate to the Leave module
    And I apply for "<leaveType>" leave from <fromDays> days from today to <toDays> days from today
    Then the leave should be applied successfully

    Examples:
      | leaveType      | fromDays | toDays |
      | CAN - Personal | 14       | 16     |
      | CAN - Vacation | 21       | 23     |
