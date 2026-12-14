package com.ruben.backend.invitation.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.invitation.entity.Invitation;
import com.ruben.backend.invitation.repository.InvitationRepository;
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

/** Accepting an invitation through the API sends the trip's Telegram group (A5), to a stub bot. */
@Tag("A5")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, StubTelegramBot.Config.class})
class GroupInviteTelegramApiE2ETest {

  private static final String STATUS = "/api/v1/invitations/{id}/status";
  private static final String PASSWORD = "secret-pass";
  private static final long BOB_TELEGRAM = 602L;
  private static final String LINK = "https://t.me/+stored";
  private static final String ACCEPTED = "{\"status\":\"ACCEPTED\"}";

  @LocalServerPort private int port;

  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private UserRepository userRepository;
  @Autowired private TripRepository tripRepository;
  @Autowired private InvitationRepository invitationRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private StubTelegramBot bot;

  private Trip trip;
  private long invitationId;

  @BeforeEach
  void setUp() {
    RestAssured.baseURI = "https://localhost";
    RestAssured.port = port;
    RestAssured.useRelaxedHTTPSValidation();

    databaseCleaner.clear();
    bot.sent().clear();
    User ana = newUser("Ana", "ana@example.com");
    User bob = newUser("Bob", "bob@example.com");
    bob.setTelegramUserId(BOB_TELEGRAM);
    bob = userRepository.save(bob);
    newUser("Carla", "carla@example.com");
    trip = new Trip(ana, "Rome", "Rome", LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17));
    trip.setTelegramGroupId(-6_001L);
    trip.setTelegramInviteLink(LINK);
    trip = tripRepository.save(trip);
    invitationId =
        invitationRepository
            .save(new Invitation(trip, ana, bob.getEmail(), bob, "a-token"))
            .getId();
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

  private int accept(String email) {
    return given()
        .cookie("AuthToken", tokenOf(email))
        .contentType(ContentType.JSON)
        .body(ACCEPTED)
        .put(STATUS, invitationId)
        .statusCode();
  }

  @Test
  void acceptingSendsTheNewParticipantTheGroupAndTheTrip() throws Exception {
    assertThat(accept("bob@example.com")).isEqualTo(200);

    // Besides the private invite, the group is told that somebody joined (A6).
    assertThat(bot.waitForMessages(2, 5000)).isTrue();
    assertThat(bot.sent())
        .filteredOn(message -> message.chatId() > 0)
        .singleElement()
        .satisfies(
            message -> {
              assertThat(message.chatId()).isEqualTo(BOB_TELEGRAM);
              assertThat(message.text())
                  .contains("«Rome»", LINK, "https://tripmate.test/trips/" + trip.getId());
            });
  }

  @Test
  void anAcceptanceThatIsRefusedSendsNothing() throws Exception {
    assertThat(accept("carla@example.com")).isEqualTo(403);
    given()
        .contentType(ContentType.JSON)
        .body(ACCEPTED)
        .put(STATUS, invitationId)
        .then()
        .statusCode(401);

    assertThat(bot.waitForMessages(1, 1500)).isFalse();
  }
}
