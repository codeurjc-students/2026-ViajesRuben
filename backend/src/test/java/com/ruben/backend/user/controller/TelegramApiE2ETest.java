package com.ruben.backend.user.controller;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.user.service.AdminAccountInitializer;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/** The Telegram endpoints of an application without a bot token, as in CI. */
@Tag("A3")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class TelegramApiE2ETest {

  private static final String TELEGRAM = "/api/v1/users/{id}/telegram";
  private static final String LINK = TELEGRAM + "/link";
  private static final String PASSWORD = "secret-pass";

  @LocalServerPort private int port;

  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private AdminAccountInitializer adminAccountInitializer;

  private long anaId;
  private String anaToken;

  @BeforeEach
  void setUp() {
    RestAssured.baseURI = "https://localhost";
    RestAssured.port = port;
    RestAssured.useRelaxedHTTPSValidation();

    databaseCleaner.clear();
    adminAccountInitializer.run(new DefaultApplicationArguments());
    anaId = register("Ana", "ana@example.com");
    anaToken = login("ana@example.com", PASSWORD);
  }

  @AfterEach
  void tearDown() {
    RestAssured.reset();
  }

  private static long register(String name, String email) {
    return given()
        .contentType(ContentType.JSON)
        .body(
            "{\"name\": \"%s\", \"email\": \"%s\", \"password\": \"%s\"}"
                .formatted(name, email, PASSWORD))
        .post("/api/v1/users")
        .then()
        .statusCode(201)
        .extract()
        .jsonPath()
        .getLong("id");
  }

  private static String login(String email, String password) {
    return given()
        .contentType(ContentType.JSON)
        .body("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password))
        .post("/api/v1/auth/login")
        .then()
        .statusCode(200)
        .extract()
        .cookie("AuthToken");
  }

  private static RequestSpecification as(String token) {
    return given().cookie("AuthToken", token);
  }

  private static void assertError(Response response, int status) {
    response
        .then()
        .statusCode(status)
        .body("status", equalTo(status))
        .body("message", notNullValue())
        .body("path", notNullValue());
  }

  @Test
  void theStatusSaysThatTelegramIsNotAvailable() {
    as(anaToken)
        .get(TELEGRAM, anaId)
        .then()
        .statusCode(200)
        .body("available", equalTo(false))
        .body("connected", equalTo(false))
        .body("size()", equalTo(2));
  }

  @Test
  void noLinkCanBeCreatedWithoutABot() {
    Response response = as(anaToken).post(LINK, anaId);

    assertError(response, 503);
    response.then().body("message", equalTo("Telegram is not available"));
  }

  @Test
  void disconnectingWithoutAConnectionIsNoContent() {
    as(anaToken).delete(TELEGRAM, anaId).then().statusCode(204);
  }

  @Test
  void anonymousRequestsAreUnauthorized() {
    assertError(given().get(TELEGRAM, anaId), 401);
    assertError(given().post(LINK, anaId), 401);
    assertError(given().delete(TELEGRAM, anaId), 401);
  }

  @Test
  void anotherUserIsForbiddenAndAMissingOneNotFound() {
    register("Bob", "bob@example.com");
    String bobToken = login("bob@example.com", PASSWORD);

    assertError(as(bobToken).get(TELEGRAM, anaId), 403);
    assertError(as(bobToken).post(LINK, anaId), 403);
    assertError(as(bobToken).delete(TELEGRAM, anaId), 403);
    assertError(as(bobToken).get(TELEGRAM, 999_999), 404);
  }

  @Test
  void theAdministratorHasNoTelegramConnection() {
    String adminToken = login("admin@test.tripmate.com", "Admin-test-1");
    long adminId = as(adminToken).get("/api/v1/auth/me").jsonPath().getLong("id");

    assertError(as(adminToken).get(TELEGRAM, adminId), 403);
    assertError(as(adminToken).post(LINK, adminId), 403);
    assertError(as(adminToken).delete(TELEGRAM, adminId), 403);
  }
}
