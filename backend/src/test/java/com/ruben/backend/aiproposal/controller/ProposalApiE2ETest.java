package com.ruben.backend.aiproposal.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.activity.repository.ActivityRepository;
import com.ruben.backend.ai.repository.AiRequestRepository;
import com.ruben.backend.user.entity.Role;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.repository.UserRepository;
import com.ruben.backend.user.service.AdminAccountInitializer;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;

/** A1: the creator and the participants ask the AI for activity proposals (fake provider). */
@Tag("A1")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ProposalApiE2ETest {

  private static final String PASSWORD = "secret-pass";
  private static final String TRIPS = "/api/v1/trips";
  private static final String TRIP_BODY =
      "{\"name\":\"Rome\",\"destination\":\"Rome\",\"startDate\":\"2027-07-10\","
          + "\"endDate\":\"2027-07-14\"}";
  private static final String PREFERENCES = "{\"preferences\":\"We love museums and pasta\"}";

  @LocalServerPort private int port;

  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private UserRepository userRepository;
  @Autowired private AiRequestRepository aiRequestRepository;
  @Autowired private ActivityRepository activityRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private AdminAccountInitializer adminAccountInitializer;

  private String anaToken;
  private String bobToken;
  private String carlaToken;
  private String adminToken;
  private long tripId;
  private String proposals;

  @BeforeEach
  void setUp() {
    RestAssured.baseURI = "https://localhost";
    RestAssured.port = port;
    RestAssured.useRelaxedHTTPSValidation();
    databaseCleaner.clear();
    adminAccountInitializer.run(new DefaultApplicationArguments());
    newUser("Ana", "ana@example.com");
    newUser("Bob", "bob@example.com");
    newUser("Carla", "carla@example.com");
    anaToken = tokenOf("ana@example.com", PASSWORD);
    bobToken = tokenOf("bob@example.com", PASSWORD);
    carlaToken = tokenOf("carla@example.com", PASSWORD);
    adminToken = tokenOf("admin@test.tripmate.com", "Admin-test-1");
    tripId =
        json(anaToken)
            .body(TRIP_BODY)
            .post(TRIPS)
            .then()
            .statusCode(201)
            .extract()
            .jsonPath()
            .getLong("id");
    proposals = TRIPS + "/" + tripId + "/ai-proposals";
    join(bobToken, "bob@example.com");
  }

  @AfterEach
  void tearDown() {
    RestAssured.reset();
  }

  // --- helpers ---

  private void newUser(String name, String email) {
    userRepository.save(new User(name, email, passwordEncoder.encode(PASSWORD), Role.USER));
  }

  private static String tokenOf(String email, String password) {
    return given()
        .contentType(ContentType.JSON)
        .body("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password))
        .post("/api/v1/auth/login")
        .then()
        .statusCode(200)
        .extract()
        .cookie("AuthToken");
  }

  private static RequestSpecification json(String token) {
    return given().cookie("AuthToken", token).contentType(ContentType.JSON);
  }

  private void join(String token, String email) {
    long id =
        json(anaToken)
            .body("{\"email\":\"%s\"}".formatted(email))
            .post(TRIPS + "/" + tripId + "/invitations")
            .then()
            .statusCode(201)
            .extract()
            .jsonPath()
            .getLong("id");
    json(token)
        .body("{\"status\":\"ACCEPTED\"}")
        .put("/api/v1/invitations/" + id + "/status")
        .then()
        .statusCode(200);
  }

  // --- tests ---

  @Test
  void theCreatorGetsTheFakeProposalsWithDatesInsideTheTrip() {
    json(anaToken)
        .body(PREFERENCES)
        .post(proposals)
        .then()
        .statusCode(200)
        .body("proposals", hasSize(3))
        .body(
            "proposals.name",
            contains("Walk through the old town", "Lunch at a local restaurant", "Museum visit"))
        .body("proposals.date", contains("2027-07-10", "2027-07-10", "2027-07-11"))
        .body("proposals[0].startTime", equalTo("10:00:00"))
        .body("proposals[1].cost", equalTo(25.0f))
        .body("proposals[1].category", equalTo("FOOD"))
        .body("proposals[0].location", notNullValue());
  }

  @Test
  void aParticipantGetsTheProposalsToo() {
    json(bobToken)
        .body(PREFERENCES)
        .post(proposals)
        .then()
        .statusCode(200)
        .body("proposals", hasSize(3));
  }

  @Test
  void theProposalsAreNotSavedAndTheItineraryStaysEmpty() {
    json(anaToken).body(PREFERENCES).post(proposals).then().statusCode(200);

    assertThat(activityRepository.count()).isZero();
    json(anaToken)
        .get(TRIPS + "/" + tripId + "/activities")
        .then()
        .statusCode(200)
        .body("content", hasSize(0));
  }

  @Test
  void everyRequestIsRecordedAsAGeneration() {
    json(anaToken).body(PREFERENCES).post(proposals).then().statusCode(200);
    json(bobToken).body(PREFERENCES).post(proposals).then().statusCode(200);

    assertThat(aiRequestRepository.findAll())
        .hasSize(2)
        .allSatisfy(
            request -> {
              assertThat(request.getType().name()).isEqualTo("GENERATE");
              assertThat(request.getModel()).isEqualTo("fake");
              assertThat(request.getResult().name()).isEqualTo("SUCCESS");
            });
  }

  @Test
  void aStrangerAndTheAdministratorGet403AndNothingIsRecorded() {
    json(carlaToken).body(PREFERENCES).post(proposals).then().statusCode(403);
    json(adminToken).body(PREFERENCES).post(proposals).then().statusCode(403);

    assertThat(aiRequestRepository.count()).isZero();
  }

  @Test
  void anUnknownTripGets404() {
    json(anaToken)
        .body(PREFERENCES)
        .post(TRIPS + "/" + (tripId + 1000) + "/ai-proposals")
        .then()
        .statusCode(404);
  }

  @Test
  void aVisitorGets401() {
    given().contentType(ContentType.JSON).body(PREFERENCES).post(proposals).then().statusCode(401);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "{}",
        "{\"preferences\":null}",
        "{\"preferences\":\"\"}",
        "{\"preferences\":\"   \"}",
        "{\"preferences\":\"not closed",
        "not json"
      })
  void invalidBodiesGet400AndNothingIsRecorded(String body) {
    json(anaToken).body(body).post(proposals).then().statusCode(400);

    assertThat(aiRequestRepository.count()).isZero();
  }

  @Test
  void preferencesOfMoreThan1000CharactersGet400() {
    json(anaToken)
        .body("{\"preferences\":\"" + "a".repeat(1001) + "\"}")
        .post(proposals)
        .then()
        .statusCode(400);
    json(anaToken)
        .body("{\"preferences\":\"" + "a".repeat(1000) + "\"}")
        .post(proposals)
        .then()
        .statusCode(200);
  }

  @Test
  void anInvalidBodyIsReportedBeforeAnUnknownTripAndBeforeAStranger() {
    json(anaToken)
        .body("{}")
        .post(TRIPS + "/" + (tripId + 1000) + "/ai-proposals")
        .then()
        .statusCode(400);
    json(carlaToken).body("{}").post(proposals).then().statusCode(400);
  }
}
