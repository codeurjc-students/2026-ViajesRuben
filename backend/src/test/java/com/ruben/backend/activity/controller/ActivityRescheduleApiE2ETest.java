package com.ruben.backend.activity.controller;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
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

/** A2: the creator applies a reviewed reorganization. */
@Tag("A2")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ActivityRescheduleApiE2ETest {

  private static final String PASSWORD = "secret-pass";
  private static final String TRIPS = "/api/v1/trips";
  private static final String TRIP_BODY =
      "{\"name\":\"Rome\",\"destination\":\"Rome\",\"startDate\":\"2027-07-10\","
          + "\"endDate\":\"2027-07-14\"}";

  @LocalServerPort private int port;

  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private AdminAccountInitializer adminAccountInitializer;

  private String anaToken;
  private String bobToken;
  private String carlaToken;
  private String adminToken;
  private long tripId;
  private String activities;
  private long museumId;
  private long lunchId;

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
    activities = TRIPS + "/" + tripId + "/activities";
    join(bobToken, "bob@example.com");
    museumId = addActivity("Museum", "10:00", "12:00");
    lunchId = addActivity("Lunch", "11:00", "13:00");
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

  private long addActivity(String name, String start, String end) {
    return json(anaToken)
        .body(
            "{\"name\":\"%s\",\"date\":\"2027-07-10\",\"startTime\":\"%s\",\"endTime\":\"%s\"}"
                .formatted(name, start, end))
        .post(TRIPS + "/" + tripId + "/activities")
        .then()
        .statusCode(201)
        .extract()
        .jsonPath()
        .getLong("id");
  }

  private static String change(long id, String date, String start, String end) {
    return "{\"activityId\":%d,\"date\":\"%s\",\"startTime\":\"%s\",\"endTime\":\"%s\"}"
        .formatted(id, date, start, end);
  }

  private static String body(String... changes) {
    return "{\"changes\":[" + String.join(",", changes) + "]}";
  }

  private String validBody() {
    return body(change(museumId, "2027-07-11", "08:00", "10:00"));
  }

  private void nothingChanged() {
    json(anaToken)
        .get(activities)
        .then()
        .statusCode(200)
        .body("content.date", contains("2027-07-10", "2027-07-10"))
        .body("content.startTime", contains("10:00:00", "11:00:00"));
  }

  // --- tests ---

  @Test
  void theCreatorAppliesAllTheChangesAndTheLogShowsThem() {
    json(anaToken)
        .body(
            body(
                change(museumId, "2027-07-11", "08:00", "10:00"),
                change(lunchId, "2027-07-11", "10:00", "12:00")))
        .patch(activities)
        .then()
        .statusCode(200)
        .body("name", contains("Museum", "Lunch"))
        .body("date", contains("2027-07-11", "2027-07-11"))
        .body("startTime", contains("08:00:00", "10:00:00"));

    json(anaToken)
        .get(TRIPS + "/" + tripId + "/activity-log")
        .then()
        .statusCode(200)
        .body("content.findAll { it.action == 'UPDATED' }", hasSize(2));
    json(anaToken)
        .get(TRIPS + "/" + tripId + "/conflicts")
        .then()
        .statusCode(200)
        .body("overlaps", hasSize(0));
  }

  @Test
  void aParticipantAStrangerAndTheAdministratorGet403() {
    json(bobToken).body(validBody()).patch(activities).then().statusCode(403);
    json(carlaToken).body(validBody()).patch(activities).then().statusCode(403);
    json(adminToken).body(validBody()).patch(activities).then().statusCode(403);

    nothingChanged();
  }

  @Test
  void aVisitorGets401() {
    given()
        .contentType(ContentType.JSON)
        .body(validBody())
        .patch(activities)
        .then()
        .statusCode(401);
  }

  @Test
  void anUnknownTripOrActivityGets404AndNothingChanges() {
    json(anaToken)
        .body(validBody())
        .patch(TRIPS + "/" + (tripId + 1000) + "/activities")
        .then()
        .statusCode(404);
    json(anaToken)
        .body(
            body(
                change(museumId, "2027-07-11", "08:00", "10:00"),
                change(lunchId + 1000, "2027-07-11", "10:00", "12:00")))
        .patch(activities)
        .then()
        .statusCode(404)
        .body("message", equalTo("Activity not found"));

    nothingChanged();
  }

  @Test
  void aDateOutsideTheTripOrARepeatedActivityGets400AndNothingChanges() {
    json(anaToken)
        .body(
            body(
                change(museumId, "2027-07-11", "08:00", "10:00"),
                change(lunchId, "2027-07-15", "10:00", "12:00")))
        .patch(activities)
        .then()
        .statusCode(400);
    json(anaToken)
        .body(
            body(
                change(museumId, "2027-07-11", "08:00", "10:00"),
                change(museumId, "2027-07-12", "08:00", "10:00")))
        .patch(activities)
        .then()
        .statusCode(400);

    nothingChanged();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "{}",
        "{\"changes\":[]}",
        "{\"changes\":[null]}",
        "{\"changes\":[{\"date\":\"2027-07-11\"}]}",
        "{\"changes\":[{\"activityId\":1}]}",
        "{\"changes\":[{\"activityId\":1,\"date\":\"tomorrow\"}]}",
        "{\"changes\":[{\"activityId\":1,\"date\":\"2027-07-11\",\"endTime\":\"10:00\"}]}",
        "{\"changes\":[{\"activityId\":1,\"date\":\"2027-07-11\",\"startTime\":\"10:00\","
            + "\"endTime\":\"09:00\"}]}",
        "not json"
      })
  void invalidBodiesGet400BeforeTheTripIsLookedUp(String invalid) {
    json(anaToken).body(invalid).patch(activities).then().statusCode(400);
    json(carlaToken).body(invalid).patch(activities).then().statusCode(400);
    json(anaToken)
        .body(invalid)
        .patch(TRIPS + "/" + (tripId + 1000) + "/activities")
        .then()
        .statusCode(400);
  }
}
