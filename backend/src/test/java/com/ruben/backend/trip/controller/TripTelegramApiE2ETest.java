package com.ruben.backend.trip.controller;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.trip.entity.Trip;
import com.ruben.backend.trip.repository.TripRepository;
import com.ruben.backend.user.entity.Role;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.repository.UserRepository;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;

/** The real application without a Telegram token, as it runs in CI: the bot is disabled. */
@Tag("A4")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class TripTelegramApiE2ETest {

  private static final String TELEGRAM = "/api/v1/trips/{id}/telegram";
  private static final String PASSWORD = "secret-pass";

  @LocalServerPort private int port;

  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private UserRepository userRepository;
  @Autowired private TripRepository tripRepository;
  @Autowired private PasswordEncoder passwordEncoder;

  private long tripId;
  private String anaToken;
  private String bobToken;

  @BeforeEach
  void setUp() {
    RestAssured.baseURI = "https://localhost";
    RestAssured.port = port;
    RestAssured.useRelaxedHTTPSValidation();

    databaseCleaner.clear();
    User ana = newUser("Ana", "ana@example.com");
    newUser("Bob", "bob@example.com");
    tripId =
        tripRepository
            .save(
                new Trip(ana, "Rome", "Rome", LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17)))
            .getId();
    anaToken = tokenOf("ana@example.com");
    bobToken = tokenOf("bob@example.com");
  }

  @AfterEach
  void tearDown() {
    RestAssured.reset();
  }

  private User newUser(String name, String email) {
    return userRepository.save(new User(name, email, passwordEncoder.encode(PASSWORD), Role.USER));
  }

  private static String tokenOf(String email) {
    return given()
        .contentType(ContentType.JSON)
        .body("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD))
        .post("/api/v1/auth/login")
        .then()
        .statusCode(200)
        .extract()
        .cookie("AuthToken");
  }

  private static RequestSpecification as(String token) {
    return given().cookie("AuthToken", token);
  }

  @Test
  void theStatusSaysThatTelegramIsNotAvailable() {
    as(anaToken)
        .get(TELEGRAM, tripId)
        .then()
        .statusCode(200)
        .body("available", equalTo(false))
        .body("creatorConnected", equalTo(false))
        .body("groupLinked", equalTo(false));
  }

  @Test
  void thereIsNoLinkWithoutABot() {
    as(anaToken)
        .post(TELEGRAM + "/link", tripId)
        .then()
        .statusCode(503)
        .body("message", equalTo("Telegram is not available"));
  }

  @Test
  void errorsComeBeforeTheMissingBot() {
    given().get(TELEGRAM, tripId).then().statusCode(401);
    given().post(TELEGRAM + "/link", tripId).then().statusCode(401);
    as(bobToken).get(TELEGRAM, tripId).then().statusCode(403);
    as(bobToken).post(TELEGRAM + "/link", tripId).then().statusCode(403);
    as(anaToken).get(TELEGRAM, 999_999).then().statusCode(404);
    as(anaToken).post(TELEGRAM + "/link", 999_999).then().statusCode(404);
  }
}
