package com.ruben.backend.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * The Telegram card against a backend without a bot token, as in CI. The states with a bot are
 * covered by the frontend tests and by {@code TelegramEnabledApiE2ETest}.
 */
@Tag("A3")
class ProfileTelegramUiE2ETest {

  private static final String PASSWORD = "secret-pass";
  // The development administrator, the same one the CI backend starts with.
  private static final String ADMIN_EMAIL = "admin@tripmate.com";
  private static final String ADMIN_PASSWORD = "admin";

  private static final By TELEGRAM_CARD =
      By.cssSelector("section[aria-labelledby='profile-telegram-title']");

  private WebDriver driver;
  private WebDriverWait wait;
  private final String baseUrl = System.getProperty("app.url", "http://localhost:5173");

  @BeforeEach
  void setUp() {
    ChromeOptions options = new ChromeOptions();
    options.addArguments("--headless=new", "--window-size=1280,900");
    driver = new ChromeDriver(options);
    wait = new WebDriverWait(driver, Duration.ofSeconds(10));
  }

  @AfterEach
  void tearDown() {
    driver.quit();
  }

  private void type(String id, String text) {
    wait.until(ExpectedConditions.visibilityOfElementLocated(By.id(id))).sendKeys(text);
  }

  private void submit() {
    wait.until(ExpectedConditions.elementToBeClickable(By.cssSelector("form button[type=submit]")))
        .click();
  }

  private void openProfile() {
    driver.get(baseUrl + "/profile");
    wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("profile-details-title")));
  }

  @Test
  void withoutABotTheProfileSaysThatTelegramIsNotAvailable() {
    driver.get(baseUrl + "/register");
    type("register-name", "Lucía");
    type("register-email", "ui-" + UUID.randomUUID() + "@example.com");
    type("register-password", PASSWORD);
    type("register-confirmation", PASSWORD);
    submit();
    wait.until(ExpectedConditions.urlContains("/trips"));

    openProfile();

    wait.until(
        ExpectedConditions.textToBePresentInElementLocated(
            TELEGRAM_CARD, "Telegram no está disponible"));
    assertThat(driver.findElement(TELEGRAM_CARD).findElements(By.tagName("button"))).isEmpty();
  }

  @Test
  void theAdministratorSeesNoTelegramCard() {
    driver.get(baseUrl + "/login");
    type("login-email", ADMIN_EMAIL);
    type("login-password", ADMIN_PASSWORD);
    submit();
    wait.until(ExpectedConditions.not(ExpectedConditions.urlContains("/login")));

    openProfile();

    assertThat(driver.findElements(TELEGRAM_CARD)).isEmpty();
  }
}
