package com.ruben.backend.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * A1: from the itinerary of a trip, the creator asks the AI (the fake provider) for proposals and
 * accepts or rejects them.
 */
@Tag("A1")
class AiProposalUiE2ETest {

  private static final String PASSWORD = "secret-pass";

  private WebDriver driver;
  private WebDriverWait wait;
  private final String baseUrl = System.getProperty("app.url", "http://localhost:5173");
  // A fresh user with a fresh trip, so the test depends on no sample data.
  private final String email = "ui-" + UUID.randomUUID() + "@example.com";
  private final String tripName = "Propuestas " + UUID.randomUUID().toString().substring(0, 8);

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

  // --- helpers ---

  private void click(By locator) {
    WebElement element = wait.until(ExpectedConditions.presenceOfElementLocated(locator));
    ((JavascriptExecutor) driver)
        .executeScript(
            "arguments[0].scrollIntoView({block: 'center', behavior: 'instant'});", element);
    wait.until(ExpectedConditions.elementToBeClickable(element)).click();
  }

  /** Selenium's clear() does not reach React's state, so the old text is selected and deleted. */
  private void replaceText(By locator, String text) {
    WebElement field = wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
    field.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE);
    field.sendKeys(text);
  }

  /** A date input takes its text in the browser's locale, so the value is set as React reads it. */
  private void setDate(String id, String isoDate) {
    wait.until(ExpectedConditions.presenceOfElementLocated(By.id(id)));
    ((JavascriptExecutor) driver)
        .executeScript(
            "const input = document.getElementById(arguments[0]);"
                + " const setter = Object.getOwnPropertyDescriptor("
                + "HTMLInputElement.prototype, 'value').set;"
                + " setter.call(input, arguments[1]);"
                + " input.dispatchEvent(new Event('input', {bubbles: true}));",
            id,
            isoDate);
  }

  private void register(String name, String address) {
    driver.get(baseUrl + "/register");
    wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("register-name")))
        .sendKeys(name);
    driver.findElement(By.id("register-email")).sendKeys(address);
    driver.findElement(By.id("register-password")).sendKeys(PASSWORD);
    driver.findElement(By.id("register-confirmation")).sendKeys(PASSWORD);
    click(By.cssSelector("form button[type='submit']"));
    wait.until(ExpectedConditions.urlContains("/trips"));
  }

  private void createTrip(String name) {
    click(By.xpath("//a[normalize-space()='Crear viaje']"));
    replaceText(By.id("trip-name"), name);
    replaceText(By.id("trip-destination"), "Roma");
    setDate("trip-start-date", "2028-08-01");
    setDate("trip-end-date", "2028-08-05");
    click(By.xpath("//button[normalize-space()='Crear viaje']"));
    wait.until(ExpectedConditions.urlMatches(".*/trips/\\d+$"));
    wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("h1"), name));
  }

  private static By proposal(String name) {
    return By.xpath("//li[.//h3[normalize-space()='" + name + "']]");
  }

  private static final By GENERATE = By.xpath("//button[normalize-space()='Generar propuestas']");

  private void openGenerator() {
    click(By.xpath("//a[normalize-space()='Proponer con IA']"));
    wait.until(ExpectedConditions.urlMatches(".*/trips/\\d+/ai-generator$"));
    wait.until(
        ExpectedConditions.textToBePresentInElementLocated(By.tagName("h1"), "Propuestas con IA"));
  }

  private void generateProposals() {
    replaceText(By.id("ai-preferences"), "Museos, comida local y planes tranquilos");
    click(GENERATE);
  }

  private static By proposalButton(String proposal, String button) {
    return By.xpath(
        "//li[.//h3[normalize-space()='"
            + proposal
            + "']]//button[normalize-space()='"
            + button
            + "']");
  }

  private void backToTrip() {
    click(By.xpath("//a[normalize-space()='Volver al viaje']"));
    wait.until(ExpectedConditions.urlMatches(".*/trips/\\d+$"));
  }

  // --- tests ---

  @Test
  void theCreatorOpensTheGeneratorFromTheItineraryAndSeesTheFakeProposals() {
    register("Lucía", email);
    createTrip(tripName);

    openGenerator();
    // Nothing is asked until the group says what it likes.
    assertThat(driver.findElement(GENERATE).isEnabled()).isFalse();

    generateProposals();

    // The fake provider always answers the same three proposals, on the first two days.
    WebElement walk =
        wait.until(
            ExpectedConditions.visibilityOfElementLocated(proposal("Walk through the old town")));
    List<WebElement> items = driver.findElements(By.cssSelector(".ai-generator__list > li"));
    assertThat(items).hasSize(3);
    assertThat(walk.getText()).contains("Día 1").contains("10:00 – 12:00").contains("Visita");
    assertThat(driver.findElement(proposal("Lunch at a local restaurant")).getText())
        .contains("Día 1")
        .contains("Comida")
        .contains("25,00");
    assertThat(driver.findElement(proposal("Museum visit")).getText())
        .contains("Día 2")
        .contains("12,50");
    // Nothing was accepted, so the itinerary is still empty.
    backToTrip();
    wait.until(
        ExpectedConditions.textToBePresentInElementLocated(
            By.cssSelector("section.itinerary"), "No hay actividades este día"));
  }

  @Test
  void onlyTheAcceptedProposalReachesTheItineraryAndTheChangeLog() {
    register("Lucía", email);
    createTrip(tripName);
    openGenerator();
    generateProposals();

    String accepted = "Walk through the old town";
    String rejected = "Museum visit";
    click(proposalButton(accepted, "Aceptar"));
    wait.until(
        ExpectedConditions.textToBePresentInElementLocated(
            proposal(accepted), "Añadida al itinerario"));
    assertThat(driver.findElement(proposalButton(accepted, "Aceptar")).isEnabled()).isFalse();
    assertThat(driver.findElement(proposalButton(accepted, "Rechazar")).isEnabled()).isFalse();

    click(proposalButton(rejected, "Rechazar"));
    wait.until(ExpectedConditions.numberOfElementsToBe(proposal(rejected), 0));

    backToTrip();
    By itinerary = By.cssSelector("section.itinerary");
    wait.until(ExpectedConditions.textToBePresentInElementLocated(itinerary, accepted));
    // The rejected proposal was for the second day.
    By secondDay = By.xpath("//button[@role='tab'][contains(normalize-space(), 'Día 2')]");
    click(secondDay);
    wait.until(ExpectedConditions.attributeToBe(secondDay, "aria-selected", "true"));
    wait.until(
        ExpectedConditions.textToBePresentInElementLocated(
            itinerary, "No hay actividades este día"));
    assertThat(driver.findElement(itinerary).getText()).doesNotContain(rejected);

    By changeLog = By.xpath("//section[@aria-labelledby='activity-log-title']");
    wait.until(
        ExpectedConditions.textToBePresentInElementLocated(
            changeLog, "Lucía añadió «" + accepted + "»"));
    assertThat(driver.findElement(changeLog).getText()).doesNotContain(rejected);
  }
}
