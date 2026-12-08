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
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * A2: the creator of a trip with two overlapping activities asks the AI (the fake provider) to
 * reorganize it, accepts the proposal, and the overlap is gone.
 */
@Tag("A2")
class AiReorganizationUiE2ETest {

  private static final String PASSWORD = "secret-pass";
  private static final String CONFLICTS = "Conflictos en el itinerario";
  private static final By MAIN = By.tagName("main");
  private static final By ITINERARY = By.cssSelector("section.itinerary");

  private WebDriver driver;
  private WebDriverWait wait;
  private final String baseUrl = System.getProperty("app.url", "http://localhost:5173");
  // A fresh user with a fresh trip, so the test depends on no sample data.
  private final String email = "ui-" + UUID.randomUUID() + "@example.com";
  private final String tripName = "Reorganizar " + UUID.randomUUID().toString().substring(0, 8);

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

  private static By link(String text) {
    return By.xpath("//a[normalize-space()='" + text + "']");
  }

  private static By button(String text) {
    return By.xpath("//button[normalize-space()='" + text + "']");
  }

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

  /** A date or time input takes its text in the browser's locale, so React's value is set. */
  private void setValue(String id, String value) {
    wait.until(ExpectedConditions.presenceOfElementLocated(By.id(id)));
    ((JavascriptExecutor) driver)
        .executeScript(
            "const input = document.getElementById(arguments[0]);"
                + " const setter = Object.getOwnPropertyDescriptor("
                + "HTMLInputElement.prototype, 'value').set;"
                + " setter.call(input, arguments[1]);"
                + " input.dispatchEvent(new Event('input', {bubbles: true}));",
            id,
            value);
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
    click(link("Crear viaje"));
    replaceText(By.id("trip-name"), name);
    replaceText(By.id("trip-destination"), "Roma");
    setValue("trip-start-date", "2028-08-01");
    setValue("trip-end-date", "2028-08-05");
    click(button("Crear viaje"));
    wait.until(ExpectedConditions.urlMatches(".*/trips/\\d+$"));
    wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("h1"), name));
  }

  private void createActivity(String name, String start, String end) {
    click(link("Nueva actividad"));
    wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("activity-name")))
        .sendKeys(name);
    setValue("activity-start-time", start);
    setValue("activity-end-time", end);
    click(button("Crear actividad"));
    wait.until(ExpectedConditions.textToBePresentInElementLocated(ITINERARY, name));
  }

  private static By change(String name) {
    return By.xpath("//li[.//h3[normalize-space()='" + name + "']]");
  }

  // --- tests ---

  @Test
  void acceptingTheReorganizationRemovesTheOverlapAndLogsTheEdits() {
    register("Lucía", email);
    createTrip(tripName);
    // Without activities there is nothing to reorganize.
    wait.until(ExpectedConditions.textToBePresentInElementLocated(ITINERARY, "No hay actividades"));
    assertThat(driver.findElements(link("Reorganizar con IA"))).isEmpty();
    createActivity("Museo", "10:00", "12:00");
    createActivity("Comida", "11:00", "13:00");
    wait.until(ExpectedConditions.textToBePresentInElementLocated(MAIN, CONFLICTS));

    click(link("Reorganizar con IA"));
    wait.until(ExpectedConditions.urlMatches(".*/trips/\\d+/ai-reorganization$"));
    wait.until(ExpectedConditions.textToBePresentInElementLocated(MAIN, "se solapan"));
    click(button("Proponer reorganización"));

    // The fake provider moves both to the last day of the trip, one after the other.
    WebElement lunch = wait.until(ExpectedConditions.visibilityOfElementLocated(change("Comida")));
    assertThat(lunch.getText()).contains("11:00 – 13:00").contains("10:00 – 12:00");
    click(button("Aceptar"));
    wait.until(
        ExpectedConditions.textToBePresentInElementLocated(MAIN, "Reorganización aplicada."));

    click(link("Ver el itinerario"));
    wait.until(ExpectedConditions.urlMatches(".*/trips/\\d+$"));
    By lastDay = By.xpath("//button[@role='tab'][contains(normalize-space(), 'Día 5')]");
    click(lastDay);
    wait.until(ExpectedConditions.textToBePresentInElementLocated(ITINERARY, "Museo"));
    wait.until(ExpectedConditions.textToBePresentInElementLocated(ITINERARY, "Comida"));
    By changeLog = By.xpath("//section[@aria-labelledby='activity-log-title']");
    wait.until(ExpectedConditions.textToBePresentInElementLocated(changeLog, "editó «Museo»"));
    wait.until(ExpectedConditions.textToBePresentInElementLocated(changeLog, "editó «Comida»"));
    assertThat(driver.findElement(MAIN).getText()).doesNotContain(CONFLICTS);
  }
}
