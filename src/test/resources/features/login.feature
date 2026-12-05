@regression
Feature: OrangeHRM Login
  As an HR user I want to log in to OrangeHRM
  So that I can access the HR modules

  Background:
    Given I am on the OrangeHRM login page

  @smoke
  Scenario: Valid login with Admin credentials
    When I login with username "Admin" and password "admin123"
    Then I should see the Dashboard page
    And the logged-in user name should be displayed

  Scenario: Login with invalid password
    When I login with username "Admin" and password "wrongPassword123"
    Then I should see an error message containing "Invalid credentials"
    And I should stay on the login page

  Scenario: Login with invalid username
    When I login with username "NoSuchUser" and password "admin123"
    Then I should see an error message containing "Invalid credentials"
    And I should stay on the login page

  Scenario: Login with empty credentials
    When I submit the login form without entering credentials
    Then I should see a validation error "Required"

  # NOTE (verified live 2026-11-29): do NOT use "admin" / "admin123" here.
  # The demo treats usernames as case-insensitive, so lowercase "admin"
  # with the correct password LOGS IN — no "Invalid credentials" banner
  # ever appears, however long the wait. That example failed in CI Run #2
  # and in the local 13/17 run (regression.json line 36) for exactly this
  # reason, not flakiness. Use a wrong password with the lowercase name.
  Scenario Outline: Login with invalid credential combinations
    When I login with username "<username>" and password "<password>"
    Then I should see an error message containing "Invalid credentials"

    Examples:
      | username | password         |
      | Admin    | Admin            |
      | admin    | wrongPassword123 |
      | Admin    | admin1234        |

  # WARNING: this scenario locks the shared demo Admin account for a while
  # and must NOT run in the same suite as the other scenarios.
  # Run it on demand only: mvn test -Dtest=LockedAccountRunner
  @locked
  Scenario: Account gets locked after 5 consecutive failed logins
    When I attempt to login with an invalid password 5 times
    Then I should see an error message containing "locked"
