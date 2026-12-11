package com.ruben.backend.user.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.matchesPattern;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.telegram.dto.Chat;
import com.ruben.backend.telegram.dto.Message;
import com.ruben.backend.telegram.dto.TelegramUser;
import com.ruben.backend.telegram.dto.Update;
import com.ruben.backend.user.StubTelegramBot;
import com.ruben.backend.user.service.TelegramStartHandler;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/**
 * The whole connection with an "enabled" stub bot. Telegram is never contacted: what the user would
 * send to the bot is handed to the handler.
 */
@Tag("A3")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, StubTelegramBot.Config.class})
class TelegramEnabledApiE2ETest {

  private static final String TELEGRAM = "/api/v1/users/{id}/telegram";
  private static final String PASSWORD = "secret-pass";
  private static final long TELEGRAM_ID = 555L;

  @LocalServerPort private int port;

  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private TelegramStartHandler startHandler;
  @Autowired private StubTelegramBot bot;

  private long anaId;
  private String anaToken;

  @BeforeEach
  void setUp() {
    RestAssured.baseURI = "https://localhost";
    RestAssured.port = port;
    RestAssured.useRelaxedHTTPSValidation();

    databaseCleaner.clear();
    bot.sent().clear();
    anaId =
        given()
            .contentType(ContentType.JSON)
            .body(
                "{\"name\": \"Ana\", \"email\": \"ana@example.com\", \"password\": \"%s\"}"
                    .formatted(PASSWORD))
            .post("/api/v1/users")
            .then()
            .statusCode(201)
            .extract()
            .jsonPath()
            .getLong("id");
    anaToken =
        given()
            .contentType(ContentType.JSON)
            .body("{\"email\": \"ana@example.com\", \"password\": \"%s\"}".formatted(PASSWORD))
            .post("/api/v1/auth/login")
            .then()
            .statusCode(200)
            .extract()
            .cookie("AuthToken");
  }

  @AfterEach
  void tearDown() {
    RestAssured.reset();
  }

  private RequestSpecification asAna() {
    return given().cookie("AuthToken", anaToken);
  }

  private void assertStatus(boolean connected) {
    asAna()
        .get(TELEGRAM, anaId)
        .then()
        .statusCode(200)
        .body("available", equalTo(true))
        .body("connected", equalTo(connected));
  }

  private void pressStart(String code) {
    startHandler.handle(
        new Update(
            1,
            new Message(
                2,
                new Chat(TELEGRAM_ID, "private", null),
                new TelegramUser(TELEGRAM_ID, false, "Ana", null),
                "/start " + code,
                null),
            null));
  }

  @Test
  void theUserConnectsThroughTheLinkAndDisconnects() {
    assertStatus(false);
    var link =
        asAna()
            .post(TELEGRAM + "/link", anaId)
            .then()
            .statusCode(200)
            .body(
                "url",
                matchesPattern(
                    "https://t\\.me/" + StubTelegramBot.USERNAME + "\\?start=[A-Za-z0-9_-]{43}"))
            .extract()
            .jsonPath();
    assertThat(Instant.parse(link.getString("expiresAt")))
        .isBetween(
            Instant.now().plus(Duration.ofMinutes(14)), Instant.now().plus(Duration.ofMinutes(15)));
    String url = link.getString("url");

    pressStart(url.substring(url.indexOf('=') + 1));

    assertStatus(true);
    assertThat(bot.sent()).extracting(StubTelegramBot.Sent::chatId).containsExactly(TELEGRAM_ID);

    asAna().delete(TELEGRAM, anaId).then().statusCode(204);
    assertStatus(false);
  }
}
