package com.ruben.backend.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * The Telegram block of the trip page against a backend without a bot token, as in CI, on Ana's
 * sample trip "Lisbon getaway". The states with a bot are covered by the frontend tests and by
 * {@code TripTelegramEnabledApiE2ETest}.
 */
@Tag("A4")
class TripTelegramUiE2ETest {

  private static final String ANA_EMAIL = "ana@tripmate.com";
  private static final String SAMPLE_PASSWORD = "Demo-2026";
  private static final String PASSWORD = "secret-pass";
  private static final String TRIP = "Lisbon getaway";

  private static final By TELEGRAM_BLOCK =
      By.cssSelector("section[aria-labelledby='trip-telegram-title']");
  private static final By PARTICIPANTS_BLOCK =
      By.cssSelector("section[aria-labelledby='participants-title']");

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

  private void click(By locator) {
    WebElement element = wait.until(ExpectedConditions.presenceOfElementLocated(locator));
    ((JavascriptExecutor) driver)
        .executeScript(
            "arguments[0].scrollIntoView({block: 'center', behavior: 'instant'});", element);
    wait.until(ExpectedConditions.elementToBeClickable(element)).click();
  }

  private void type(String id, String text) {
    wait.until(ExpectedConditions.visibilityOfElementLocated(By.id(id))).sendKeys(text);
  }

  private static By logoutButton() {
    return By.xpath("//button[normalize-space()='Cerrar sesión']");
  }

  private void logOut() {
    click(logoutButton());
    wait.until(ExpectedConditions.invisibilityOfElementLocated(logoutButton()));
  }

  private void logIn(String email, String password) {
    driver.get(baseUrl + "/login");
    type("login-email", email);
    type("login-password", password);
    click(By.cssSelector("form button[type='submit']"));
    wait.until(ExpectedConditions.urlContains("/trips"));
    wait.until(ExpectedConditions.visibilityOfElementLocated(logoutButton()));
  }

  private void openTrip() {
    click(By.xpath("//ul[@id='trips']//a[normalize-space()='" + TRIP + "']"));
    wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("h1"), TRIP));
  }

  @Test
  void withoutABotTheCreatorIsToldThatTelegramIsNotAvailable() {
    logIn(ANA_EMAIL, SAMPLE_PASSWORD);
    openTrip();

    wait.until(
        ExpectedConditions.textToBePresentInElementLocated(
            TELEGRAM_BLOCK, "Telegram no está disponible"));
    assertThat(driver.findElement(TELEGRAM_BLOCK).findElements(By.tagName("button"))).isEmpty();
  }

  @Test
  void aParticipantSeesNoTelegramBlock() {
    String guest = "guest-" + UUID.randomUUID() + "@example.com";
    driver.get(baseUrl + "/register");
    type("register-name", "Lucía");
    type("register-email", guest);
    type("register-password", PASSWORD);
    type("register-confirmation", PASSWORD);
    click(By.cssSelector("form button[type='submit']"));
    wait.until(ExpectedConditions.visibilityOfElementLocated(logoutButton()));
    logOut();

    logIn(ANA_EMAIL, SAMPLE_PASSWORD);
    openTrip();
    type("invitation-email", guest);
    click(By.xpath("//button[normalize-space()='Enviar invitación']"));
    wait.until(
        ExpectedConditions.visibilityOfElementLocated(
            By.xpath("//li//span[normalize-space()='" + guest + "']")));
    logOut();

    logIn(guest, PASSWORD);
    click(By.xpath("//button[@aria-label='Aceptar invitación a " + TRIP + "']"));
    openTrip();

    wait.until(ExpectedConditions.visibilityOfElementLocated(PARTICIPANTS_BLOCK));
    assertThat(driver.findElements(TELEGRAM_BLOCK)).isEmpty();
  }
}
