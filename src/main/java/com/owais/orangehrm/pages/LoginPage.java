package com.owais.orangehrm.pages;

import com.owais.orangehrm.utils.WaitUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;

/** Login page — https://opensource-demo.orangehrmlive.com/web/index.php/auth/login */
public class LoginPage extends BasePage {

    private static final By USERNAME = By.name("username");
    private static final By PASSWORD = By.name("password");
    private static final By LOGIN_BUTTON = By.cssSelector("button[type='submit']");
    private static final By ALERT_TEXT = By.cssSelector(".oxd-alert-content-text");
    private static final By FIELD_ERROR = By.cssSelector(".oxd-input-field-error-message");

    @FindBy(name = "username")
    private WebElement usernameInput;

    @FindBy(name = "password")
    private WebElement passwordInput;

    @FindBy(css = "button[type='submit']")
    private WebElement loginButton;

    public LoginPage(WebDriver driver) {
        super(driver);
    }

    public void open(String baseUrl) {
        // The shared demo sometimes does not answer the first page load
        // at all — "Timed out receiving message from renderer: 59.114"
        // at driver.get() (seen 2026-11-27 and again 2026-11-30, when the
        // login page stayed blank). One retry, then the wait below fails
        // honestly if the page still does not load.
        try {
            driver.get(baseUrl + "/web/index.php/auth/login");
        } catch (TimeoutException e) {
            driver.get(baseUrl + "/web/index.php/auth/login");
        }
        WaitUtils.waitForVisibility(driver, USERNAME);
    }

    public boolean isLoginPageDisplayed() {
        return isDisplayed(USERNAME) && isDisplayed(PASSWORD);
    }

    public void login(String username, String password) {
        type(usernameInput, username);
        type(passwordInput, password);
        click(loginButton);
    }

    public void loginWithoutCredentials() {
        click(loginButton);
    }

    /** Text of the red "Invalid credentials" / "Account locked" banner, or null.
     * Waits the full explicit wait (30s, not 5s): the banner has been
     * missed more than once in 5s — CI Run #1, CI Run #2, and the local
     * 12/17 (2026-11-28) and 14/17 (2026-11-29) runs each lost a different
     * invalid-credential example to "No error banner was shown". */
    public String getAlertText() {
        try {
            return WaitUtils.waitForVisibility(driver, ALERT_TEXT, 30).getText();
        } catch (Exception e) {
            return null;
        }
    }

    /** Inline "Required" message shown under an empty field, or null. */
    public String getFieldErrorText() {
        try {
            return WaitUtils.waitForVisibility(driver, FIELD_ERROR, 5).getText();
        } catch (Exception e) {
            return null;
        }
    }

    public boolean isFieldErrorDisplayed() {
        return isDisplayed(FIELD_ERROR);
    }
}
