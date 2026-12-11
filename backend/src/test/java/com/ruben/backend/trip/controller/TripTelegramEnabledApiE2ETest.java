package com.ruben.backend.trip.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.matchesPattern;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.participation.entity.Participation;
import com.ruben.backend.participation.repository.ParticipationRepository;
import com.ruben.backend.telegram.dto.Chat;
import com.ruben.backend.telegram.dto.Message;
import com.ruben.backend.telegram.dto.TelegramUser;
import com.ruben.backend.telegram.dto.Update;
import com.ruben.backend.trip.entity.Trip;
import com.ruben.backend.trip.repository.TripRepository;
import com.ruben.backend.trip.service.TripTelegramGroupHandler;
import com.ruben.backend.user.StubTelegramBot;
import com.ruben.backend.user.entity.Role;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.repository.UserRepository;
import com.ruben.backend.user.service.AdminAccountInitializer;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Creating a trip's group with an "enabled" stub bot. Telegram is never contacted: what the group
 * would send to the bot is handed to the handler.
 */
@Tag("A4")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, StubTelegramBot.Config.class})
class TripTelegramEnabledApiE2ETest {

  private static final String TELEGRAM = "/api/v1/trips/{id}/telegram";
  private static final String PASSWORD = "secret-pass";
  private static final long TELEGRAM_ID = 555L;
  private static final long CHAT_ID = -4_002L;

  @LocalServerPort private int port;

  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private UserRepository userRepository;
  @Autowired private TripRepository tripRepository;
  @Autowired private ParticipationRepository participationRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private AdminAccountInitializer adminAccountInitializer;
  @Autowired private TripTelegramGroupHandler groupHandler;
  @Autowired private StubTelegramBot bot;

  private User ana;
  private Trip trip;

  @BeforeEach
  void setUp() {
    RestAssured.baseURI = "https://localhost";
    RestAssured.port = port;
    RestAssured.useRelaxedHTTPSValidation();

    databaseCleaner.clear();
    bot.sent().clear();
    adminAccountInitializer.run(new DefaultApplicationArguments());
    ana = newUser("Ana", "ana@example.com");
    ana.setTelegramUserId(TELEGRAM_ID);
    ana = userRepository.save(ana);
    trip =
        tripRepository.save(
            new Trip(ana, "Rome", "Rome", LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17)));
    participationRepository.save(new Participation(trip, newUser("Bob", "bob@example.com")));
    newUser("Carla", "carla@example.com");
  }

  @AfterEach
  void tearDown() {
    RestAssured.reset();
  }

  private User newUser(String name, String email) {
    return userRepository.save(new User(name, email, passwordEncoder.encode(PASSWORD), Role.USER));
  }

  private static RequestSpecification as(String email, String password) {
    String token =
        given()
            .contentType(ContentType.JSON)
            .body("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password))
            .post("/api/v1/auth/login")
            .then()
            .statusCode(200)
            .extract()
            .cookie("AuthToken");
    return given().cookie("AuthToken", token);
  }

  private static RequestSpecification asAna() {
    return as("ana@example.com", PASSWORD);
  }

  private void assertStatus(boolean groupLinked) {
    asAna()
        .get(TELEGRAM, trip.getId())
        .then()
        .statusCode(200)
        .body("available", equalTo(true))
        .body("creatorConnected", equalTo(true))
        .body("groupLinked", equalTo(groupLinked));
  }

  @Test
  void theCreatorLinksAGroupThroughTheLink() {
    assertStatus(false);
    var link =
        asAna()
            .post(TELEGRAM + "/link", trip.getId())
            .then()
            .statusCode(200)
            .body(
                "url",
                matchesPattern(
                    "https://t\\.me/"
                        + StubTelegramBot.USERNAME
                        + "\\?startgroup=[A-Za-z0-9_-]{43}&admin=invite_users"))
            .extract()
            .jsonPath();
    assertThat(Instant.parse(link.getString("expiresAt")))
        .isBetween(
            Instant.now().plus(Duration.ofMinutes(14)), Instant.now().plus(Duration.ofMinutes(15)));
    String code = link.getString("url").replaceAll(".*startgroup=([^&]*).*", "$1");

    groupHandler.handle(
        new Update(
            1,
            new Message(
                2,
                new Chat(CHAT_ID, "group", "Rome"),
                new TelegramUser(TELEGRAM_ID, false, "Ana", null),
                "/start@" + StubTelegramBot.USERNAME + " " + code,
                null),
            null));

    assertStatus(true);
    assertThat(bot.sent()).extracting(StubTelegramBot.Sent::chatId).containsExactly(CHAT_ID);
    asAna().post(TELEGRAM + "/link", trip.getId()).then().statusCode(409);
  }

  @Test
  void onlyTheCreatorMayUseTheGroup() {
    // A participant, a stranger and the administrator; a request cannot be reused.
    String[][] others = {
      {"bob@example.com", PASSWORD},
      {"carla@example.com", PASSWORD},
      {"admin@test.tripmate.com", "Admin-test-1"}
    };
    for (String[] other : others) {
      as(other[0], other[1]).get(TELEGRAM, trip.getId()).then().statusCode(403);
      as(other[0], other[1]).post(TELEGRAM + "/link", trip.getId()).then().statusCode(403);
    }
    given().get(TELEGRAM, trip.getId()).then().statusCode(401);
    given().post(TELEGRAM + "/link", trip.getId()).then().statusCode(401);
    asAna().post(TELEGRAM + "/link", 999_999).then().statusCode(404);
  }

  @Test
  void aCreatorWithoutTelegramGetsAConflict() {
    ana.setTelegramUserId(null);
    userRepository.save(ana);

    asAna()
        .post(TELEGRAM + "/link", trip.getId())
        .then()
        .statusCode(409)
        .body("message", equalTo("Connect your Telegram account first"));
  }
}
