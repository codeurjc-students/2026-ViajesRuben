package com.ruben.backend.aiproposal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.activity.dto.ActivityDTO;
import com.ruben.backend.activity.dto.ActivityRequest;
import com.ruben.backend.activity.dto.ScheduleChangeRequest;
import com.ruben.backend.activity.service.ActivityService;
import com.ruben.backend.aiproposal.dto.ScheduleChangeDTO;
import com.ruben.backend.common.error.BadRequestException;
import com.ruben.backend.common.error.ConflictException;
import com.ruben.backend.common.error.ResourceNotFoundException;
import com.ruben.backend.common.security.TripMateUserDetails;
import com.ruben.backend.common.security.TripMateUserDetailsService;
import com.ruben.backend.trip.dto.TripDTO;
import com.ruben.backend.trip.dto.TripRequest;
import com.ruben.backend.trip.service.TripService;
import com.ruben.backend.user.dto.RegisterRequest;
import com.ruben.backend.user.dto.UserDTO;
import com.ruben.backend.user.service.UserService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@Tag("A2")
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ReorganizationServiceIntegrationTest {

  private static final LocalDate START = LocalDate.of(2027, 7, 10);
  private static final LocalDate END = LocalDate.of(2027, 7, 14);

  @Autowired private ReorganizationService reorganizationService;
  @Autowired private ActivityService activityService;
  @Autowired private TripService tripService;
  @Autowired private UserService userService;
  @Autowired private TripMateUserDetailsService userDetailsService;
  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private JdbcTemplate jdbcTemplate;

  private UserDTO ana;
  private TripDTO trip;

  @BeforeEach
  void setUp() {
    databaseCleaner.clear();
    ana = userService.register(new RegisterRequest("Ana", "ana@example.com", "secret-pass"));
    TripMateUserDetails details = userDetailsService.loadUserById(ana.id());
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                details, null, details.getAuthorities()));
    trip = tripService.create(new TripRequest("Rome", "Rome", START, END, null, null));
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  private ActivityDTO add(String name, String start, String end) {
    return activityService.create(
        trip.id(),
        new ActivityRequest(
            name, START, LocalTime.parse(start), LocalTime.parse(end), null, null, null, null));
  }

  @Test
  void aTripWithAnOverlapGetsAProposalThatRemovesItAndNothingIsSaved() {
    ActivityDTO museum = add("Museum", "10:00", "12:00");
    ActivityDTO lunch = add("Lunch", "11:00", "13:00");

    assertThat(reorganizationService.propose(trip.id()).changes())
        .extracting(
            ScheduleChangeDTO::activityId,
            ScheduleChangeDTO::date,
            ScheduleChangeDTO::startTime,
            ScheduleChangeDTO::endTime)
        .containsExactly(
            tuple(museum.id(), END, LocalTime.of(8, 0), LocalTime.of(10, 0)),
            tuple(lunch.id(), END, LocalTime.of(10, 0), LocalTime.of(12, 0)));

    assertThat(activityService.findById(trip.id(), museum.id()).date()).isEqualTo(START);
    Map<String, Object> row = jdbcTemplate.queryForMap("select * from ai_request");
    assertThat(row)
        .containsEntry("user_id", ana.id())
        .containsEntry("type", "REORGANIZE")
        .containsEntry("model", "fake")
        .containsEntry("result", "SUCCESS");
  }

  @Test
  void aTripWithoutConflictsGetsNoChange() {
    add("Museum", "10:00", "12:00");

    assertThat(reorganizationService.propose(trip.id()).changes()).isEmpty();
  }

  @Test
  void aTripWithoutActivitiesIsAConflictAndNothingIsRecorded() {
    assertThatThrownBy(() -> reorganizationService.propose(trip.id()))
        .isInstanceOf(ConflictException.class);

    assertThat(jdbcTemplate.queryForObject("select count(*) from ai_request", Long.class)).isZero();
  }

  private static ScheduleChangeRequest moveTo(ActivityDTO activity, LocalDate date, String start) {
    LocalTime time = LocalTime.parse(start);
    return new ScheduleChangeRequest(activity.id(), date, time, time.plusHours(1));
  }

  private long editEntries() {
    return jdbcTemplate.queryForObject(
        "select count(*) from activity_log_entry where action = 'UPDATED'", Long.class);
  }

  private LocalTime startOf(ActivityDTO activity) {
    return activityService.findById(trip.id(), activity.id()).startTime();
  }

  @Test
  void applyingChangesTheActivitiesAndLogsOneEditForEach() {
    ActivityDTO museum = add("Museum", "10:00", "12:00");
    ActivityDTO lunch = add("Lunch", "11:00", "13:00");

    activityService.reschedule(
        trip.id(), List.of(moveTo(museum, END, "08:00"), moveTo(lunch, END, "09:00")));

    assertThat(activityService.findAllInOrder(trip.id()))
        .extracting(ActivityDTO::name, ActivityDTO::date, ActivityDTO::startTime)
        .containsExactly(
            tuple("Museum", END, LocalTime.of(8, 0)), tuple("Lunch", END, LocalTime.of(9, 0)));
    assertThat(editEntries()).isEqualTo(2);
  }

  @Test
  void anActivityOfAnotherTripChangesNothing() {
    ActivityDTO museum = add("Museum", "10:00", "12:00");
    TripDTO other = tripService.create(new TripRequest("Paris", "Paris", START, END, null, null));
    ActivityDTO foreign =
        activityService.create(
            other.id(), new ActivityRequest("Louvre", START, null, null, null, null, null, null));

    assertThatThrownBy(
            () ->
                activityService.reschedule(
                    trip.id(),
                    List.of(moveTo(museum, END, "08:00"), moveTo(foreign, END, "09:00"))))
        .isInstanceOf(ResourceNotFoundException.class);

    assertThat(startOf(museum)).isEqualTo(LocalTime.of(10, 0));
    assertThat(editEntries()).isZero();
  }

  @Test
  void aDateOutsideTheTripChangesNothing() {
    ActivityDTO museum = add("Museum", "10:00", "12:00");
    ActivityDTO lunch = add("Lunch", "11:00", "13:00");

    assertThatThrownBy(
            () ->
                activityService.reschedule(
                    trip.id(),
                    List.of(moveTo(museum, END, "08:00"), moveTo(lunch, END.plusDays(1), "09:00"))))
        .isInstanceOf(BadRequestException.class);

    assertThat(startOf(museum)).isEqualTo(LocalTime.of(10, 0));
    assertThat(editEntries()).isZero();
  }
}
