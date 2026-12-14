package com.ruben.backend.trip.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.participation.entity.Participation;
import com.ruben.backend.participation.repository.ParticipationRepository;
import com.ruben.backend.trip.entity.Trip;
import com.ruben.backend.trip.repository.TripRepository;
import com.ruben.backend.user.StubTelegramBot;
import com.ruben.backend.user.entity.Role;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.repository.UserRepository;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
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

/** The group messages about trip changes (A6), made through the REST API, with a stub bot. */
@Tag("A6")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, StubTelegramBot.Config.class})
class TripChangeTelegramApiE2ETest {

  private static final long CHAT_ID = -8_001L;
  private static final String PASSWORD = "secret-pass";

  @LocalServerPort private int port;

  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private UserRepository userRepository;
  @Autowired private TripRepository tripRepository;
  @Autowired private ParticipationRepository participationRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private StubTelegramBot bot;

  private Trip trip;
  private User bob;

  @BeforeEach
  void setUp() {
    RestAssured.baseURI = "https://localhost";
    RestAssured.port = port;
    RestAssured.useRelaxedHTTPSValidation();

    databaseCleaner.clear();
    bot.sent().clear();
    User ana = newUser("Ana", "ana@example.com");
    bob = newUser("Bob", "bob@example.com");
    newUser("Carla", "carla@example.com");
    trip = new Trip(ana, "Rome", "Rome", LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17));
    trip.setTelegramGroupId(CHAT_ID);
    trip = tripRepository.save(trip);
    participationRepository.save(new Participation(trip, bob));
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

  private int changeEndDate(String email) {
    return given()
        .cookie("AuthToken", tokenOf(email))
        .contentType(ContentType.JSON)
        .body(
            "{\"name\":\"Rome\",\"destination\":\"Rome\",\"startDate\":\"2027-07-10\","
                + "\"endDate\":\"2027-07-19\"}")
        .put("/api/v1/trips/{id}", trip.getId())
        .statusCode();
  }

  private void assertGroupGets(String... lines) throws InterruptedException {
    assertThat(bot.waitForMessages(1, 5000)).isTrue();
    assertThat(bot.sent())
        .containsExactly(
            new StubTelegramBot.Sent(
                CHAT_ID,
                String.join("\n", lines)
                    + "\nVer el viaje: https://tripmate.test/trips/"
                    + trip.getId()));
  }

  @Test
  void changingTheDatesTellsTheGroup() throws Exception {
    assertThat(changeEndDate("ana@example.com")).isEqualTo(200);

    assertGroupGets(
        "Ana ha cambiado las fechas del viaje: del 10/07/2027 al 19/07/2027"
            + " (antes, del 10/07/2027 al 17/07/2027).");
  }

  @Test
  void creatingAnActivityTellsTheGroup() throws Exception {
    given()
        .cookie("AuthToken", tokenOf("ana@example.com"))
        .contentType(ContentType.JSON)
        .body("{\"name\":\"Colosseum\",\"date\":\"2027-07-11\"}")
        .post("/api/v1/trips/{id}/activities", trip.getId())
        .then()
        .statusCode(201);

    assertGroupGets("Ana ha añadido la actividad «Colosseum».");
  }

  @Test
  void removingAParticipantTellsTheGroup() throws Exception {
    given()
        .cookie("AuthToken", tokenOf("ana@example.com"))
        .delete("/api/v1/trips/{id}/participants/{userId}", trip.getId(), bob.getId())
        .then()
        .statusCode(204);

    assertGroupGets("Ana ha quitado a Bob del viaje.");
  }

  @Test
  void aRefusedChangeSendsNothing() throws Exception {
    assertThat(changeEndDate("carla@example.com")).isEqualTo(403);

    assertThat(bot.waitForMessages(1, 1500)).isFalse();
  }
}
