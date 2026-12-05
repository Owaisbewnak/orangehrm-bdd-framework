@regression
Feature: PIM — Add and Search Employee
  As an HR admin I want to add and search employees in PIM
  So that employee records stay accurate and findable

  Background:
    Given I am logged in as the Admin user

  @smoke
  Scenario: Add a new employee with a unique name
    When I navigate to the PIM module
    And I add a new employee with a generated unique name
    Then the employee should be created successfully
    And the Personal Details page should be displayed

  # Self-contained (changed 2026-11-30): this scenario used to search for
  # a demo employee ("Linda Anderson", then "John Mike Doe"), but the
  # shared demo's data is deleted by other users — a live check on
  # 2026-11-30 showed typing both "John Doe" and "John Mike Doe" in PIM
  # returns "No Records Found", and the 15/17 run the same morning failed
  # this scenario on the autocomplete wait for the same reason. So the
  # scenario now creates its own employee with a generated unique name
  # (first "AutoXXX", last "TestYYY", no middle name), goes back to the
  # Employee List, and searches for that same employee. It no longer
  # depends on any demo data.
  Scenario: Search for an existing employee
    When I navigate to the PIM module
    And I add a new employee with a generated unique name
    And I navigate to the PIM module
    And I search for the employee I just added
    Then the search results should contain the employee I just added

  Scenario: Search for a non-existent employee
    When I navigate to the PIM module
    And I search for a non-existent employee "ZzzNoSuch Employee"
    Then I should see "No Records Found"

  Scenario Outline: Add employees with different name combinations
    When I navigate to the PIM module
    And I add an employee with first name "<firstName>" and last name "<lastName>"
    Then the employee should be created successfully

    Examples:
      | firstName | lastName |
      | Priya     | Sharma   |
      | Rahul     | Verma    |

  Scenario: Add an employee from the JSON test data file
    When I navigate to the PIM module
    And I add the first employee from the test data file
    Then the employee should be created successfully
    And the Personal Details page should be displayed
