package com.ruben.backend.aiproposal.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;

/** A2: the creator asks the AI to reorganize the itinerary (fake provider). */
@Tag("A2")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ReorganizationApiE2ETest {

  private static final String PASSWORD = "secret-pass";
  private static final String TRIPS = "/api/v1/trips";
  private static final String TRIP_BODY =
      "{\"name\":\"Rome\",\"destination\":\"Rome\",\"startDate\":\"2027-07-10\","
          + "\"endDate\":\"2027-07-14\"}";

  @LocalServerPort private int port;

  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private UserRepository userRepository;
  @Autowired private AiRequestRepository aiRequestRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private AdminAccountInitializer adminAccountInitializer;

  private String anaToken;
  private String bobToken;
  private String carlaToken;
  private String adminToken;
  private long tripId;
  private String reorganization;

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
    reorganization = TRIPS + "/" + tripId + "/ai-reorganization";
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

  private void addActivity(String name, String start, String end) {
    json(anaToken)
        .body(
            "{\"name\":\"%s\",\"date\":\"2027-07-10\",\"startTime\":\"%s\",\"endTime\":\"%s\"}"
                .formatted(name, start, end))
        .post(TRIPS + "/" + tripId + "/activities")
        .then()
        .statusCode(201);
  }

  private void addOverlap() {
    addActivity("Museum", "10:00", "12:00");
    addActivity("Lunch", "11:00", "13:00");
  }

  // --- tests ---

  @Test
  void theCreatorGetsTheChangesWithTheScheduleBeforeAndAfter() {
    addOverlap();

    json(anaToken)
        .post(reorganization)
        .then()
        .statusCode(200)
        .body("changes", hasSize(2))
        .body("changes.name", contains("Museum", "Lunch"))
        .body("changes[0].activityId", notNullValue())
        .body("changes[0].currentDate", equalTo("2027-07-10"))
        .body("changes[0].currentStartTime", equalTo("10:00:00"))
        .body("changes[0].currentEndTime", equalTo("12:00:00"))
        .body("changes[0].date", equalTo("2027-07-14"))
        .body("changes[0].startTime", equalTo("08:00:00"))
        .body("changes[0].endTime", equalTo("10:00:00"));

    assertThat(aiRequestRepository.findAll())
        .singleElement()
        .satisfies(request -> assertThat(request.getType().name()).isEqualTo("REORGANIZE"));
  }

  @Test
  void aTripWithoutConflictsGetsAnEmptyList() {
    addActivity("Museum", "10:00", "12:00");

    json(anaToken).post(reorganization).then().statusCode(200).body("changes", hasSize(0));
  }

  @Test
  void aTripWithoutActivitiesGets409() {
    json(anaToken).post(reorganization).then().statusCode(409);

    assertThat(aiRequestRepository.count()).isZero();
  }

  @Test
  void aParticipantAStrangerAndTheAdministratorGet403AndNothingIsRecorded() {
    addOverlap();

    json(bobToken).post(reorganization).then().statusCode(403);
    json(carlaToken).post(reorganization).then().statusCode(403);
    json(adminToken).post(reorganization).then().statusCode(403);

    assertThat(aiRequestRepository.count()).isZero();
  }

  @Test
  void anUnknownTripGets404() {
    json(anaToken)
        .post(TRIPS + "/" + (tripId + 1000) + "/ai-reorganization")
        .then()
        .statusCode(404);
  }

  @Test
  void aVisitorGets401() {
    given().post(reorganization).then().statusCode(401);
  }
}
