package com.ruben.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.activity.dto.ActivityRequest;
import com.ruben.backend.activity.dto.ScheduleChangeRequest;
import com.ruben.backend.activity.entity.Activity;
import com.ruben.backend.activity.entity.ActivityLogAction;
import com.ruben.backend.activity.repository.ActivityRepository;
import com.ruben.backend.activity.service.ActivityService;
import com.ruben.backend.aiproposal.dto.ActivityProposalDTO;
import com.ruben.backend.aiproposal.dto.ProposalRequest;
import com.ruben.backend.aiproposal.service.ProposalService;
import com.ruben.backend.common.security.TripMateUserDetails;
import com.ruben.backend.common.security.TripMateUserDetailsService;
import com.ruben.backend.invitation.entity.Invitation;
import com.ruben.backend.invitation.entity.InvitationStatus;
import com.ruben.backend.invitation.repository.InvitationRepository;
import com.ruben.backend.invitation.service.InvitationService;
import com.ruben.backend.notification.event.ItineraryChangedEvent;
import com.ruben.backend.notification.event.ParticipantJoinedEvent;
import com.ruben.backend.notification.event.ParticipantLeftEvent;
import com.ruben.backend.notification.event.TripDatesChangedEvent;
import com.ruben.backend.participation.entity.Participation;
import com.ruben.backend.participation.repository.ParticipationRepository;
import com.ruben.backend.participation.service.ParticipantService;
import com.ruben.backend.trip.dto.GroupInvite;
import com.ruben.backend.trip.dto.TripRequest;
import com.ruben.backend.trip.entity.Trip;
import com.ruben.backend.trip.repository.TripRepository;
import com.ruben.backend.trip.service.TripService;
import com.ruben.backend.user.StubTelegramBot;
import com.ruben.backend.user.dto.RegisterRequest;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.repository.UserRepository;
import com.ruben.backend.user.service.UserService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The messages to a trip's Telegram group when the trip changes (A6), with the real database and
 * events and a bot that records what it is asked to send.
 */
@Tag("A6")
@SpringBootTest
@Import({TestcontainersConfiguration.class, StubTelegramBot.Config.class})
class TripChangeTelegramIntegrationTest {

  private static final long CHAT_ID = -7_001L;
  private static final long BOB_TELEGRAM = 701L;
  private static final LocalDate START = LocalDate.of(2027, 7, 10);
  private static final LocalDate END = LocalDate.of(2027, 7, 17);

  /** Time to wait to be sure that nothing else is sent: the send itself takes milliseconds. */
  private static final long SILENCE_MILLIS = 1500;

  private static final long ARRIVAL_MILLIS = 5000;

  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private UserService userService;
  @Autowired private UserRepository userRepository;
  @Autowired private TripRepository tripRepository;
  @Autowired private ActivityRepository activityRepository;
  @Autowired private ParticipationRepository participationRepository;
  @Autowired private InvitationRepository invitationRepository;
  @Autowired private TripService tripService;
  @Autowired private ActivityService activityService;
  @Autowired private ProposalService proposalService;
  @Autowired private InvitationService invitationService;
  @Autowired private ParticipantService participantService;
  @Autowired private TripMateUserDetailsService userDetailsService;
  @Autowired private TransactionTemplate transactions;
  @Autowired private TripChangeComposer composer;
  @Autowired private GroupInviteComposer inviteComposer;
  @Autowired private StubTelegramBot bot;

  private User ana;
  private User bob;
  private long tripId;

  @BeforeEach
  void setUp() {
    databaseCleaner.clear();
    bot.sent().clear();
    ana = newUser("Ana", "ana@example.com");
    bob = newUser("Bob", "bob@example.com");
    Trip trip = new Trip(ana, "Rome", "Rome", START, END);
    trip.setTelegramGroupId(CHAT_ID);
    tripId = tripRepository.save(trip).getId();
    logIn(ana);
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  private User newUser(String name, String email) {
    long id = userService.register(new RegisterRequest(name, email, "secret-pass")).id();
    return userRepository.findById(id).orElseThrow();
  }

  private void logIn(User user) {
    TripMateUserDetails details = userDetailsService.loadUserById(user.getId());
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                details, null, details.getAuthorities()));
  }

  private Trip trip() {
    return tripRepository.findById(tripId).orElseThrow();
  }

  private void join(User user) {
    participationRepository.save(new Participation(trip(), user));
  }

  /** Stored directly, so that setting up sends nothing. */
  private long existingActivity(String name) {
    return activityRepository.save(new Activity(trip(), ana, name, START)).getId();
  }

  private long invite(User user) {
    return invitationRepository
        .save(new Invitation(trip(), ana, user.getEmail(), user, "token-" + user.getId()))
        .getId();
  }

  private static TripRequest tripRequest(String name, LocalDate end) {
    return new TripRequest(name, "Rome", START, end, null, null);
  }

  private static ActivityRequest activityRequest(String name, String location) {
    return new ActivityRequest(name, START, null, null, location, null, null, null);
  }

  private String itinerary(ActivityLogAction action, String activity, String... changedFields) {
    return composer.compose(
        new ItineraryChangedEvent(tripId, "Ana", action, activity, List.of(changedFields)));
  }

  /** Exactly these messages reach the group, and nothing else comes later. */
  private void assertGroupGets(String... texts) throws InterruptedException {
    assertThat(bot.waitForMessages(texts.length, ARRIVAL_MILLIS)).isTrue();
    assertThat(bot.waitForMessages(texts.length + 1, SILENCE_MILLIS)).isFalse();
    assertThat(bot.sent())
        .containsExactlyInAnyOrder(
            Arrays.stream(texts)
                .map(text -> new StubTelegramBot.Sent(CHAT_ID, text))
                .toArray(StubTelegramBot.Sent[]::new));
  }

  private void assertSilence() {
    try {
      assertThat(bot.waitForMessages(1, SILENCE_MILLIS)).isFalse();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  @Test
  void changingTheDatesTellsTheGroup() throws Exception {
    tripService.update(tripId, tripRequest("Rome", END.plusDays(2)));

    assertGroupGets(
        composer.compose(
            new TripDatesChangedEvent(tripId, "Ana", START, END, START, END.plusDays(2))));
  }

  @Test
  void changingOtherFieldsOfTheTripSendsNothing() {
    tripService.update(tripId, tripRequest("Rome in summer", END));

    assertSilence();
  }

  @Test
  void addingAnActivityTellsTheGroup() throws Exception {
    activityService.create(tripId, activityRequest("Colosseum", null));

    assertGroupGets(itinerary(ActivityLogAction.CREATED, "Colosseum"));
  }

  @Test
  void editingAnActivityTellsTheGroupWhatChanged() throws Exception {
    long id = existingActivity("Colosseum");

    activityService.update(tripId, id, activityRequest("Forum", "Via Sacra"));

    assertGroupGets(itinerary(ActivityLogAction.UPDATED, "Forum", "name", "location"));
  }

  @Test
  void savingAnActivityWithoutChangesSendsNothing() {
    long id = existingActivity("Colosseum");

    activityService.update(tripId, id, activityRequest("Colosseum", null));

    assertSilence();
  }

  @Test
  void deletingAnActivityTellsTheGroup() throws Exception {
    long id = existingActivity("Colosseum");

    activityService.delete(tripId, id);

    assertGroupGets(itinerary(ActivityLogAction.DELETED, "Colosseum"));
  }

  @Test
  void acceptingAnAiProposalTellsTheGroup() throws Exception {
    ActivityProposalDTO proposal =
        proposalService
            .generate(tripId, new ProposalRequest("We love museums"))
            .proposals()
            .getFirst();
    assertSilence(); // Asking for proposals changes nothing.

    // Accepting a proposal is creating that activity.
    activityService.create(
        tripId,
        new ActivityRequest(
            proposal.name(),
            proposal.date(),
            proposal.startTime(),
            proposal.endTime(),
            proposal.location(),
            proposal.description(),
            proposal.cost(),
            proposal.category()));

    assertGroupGets(itinerary(ActivityLogAction.CREATED, proposal.name()));
  }

  @Test
  void applyingARescheduleSendsOneMessagePerMovedActivity() throws Exception {
    long moved = existingActivity("Colosseum");
    long delayed = existingActivity("Forum");
    long untouched = existingActivity("Pantheon");

    activityService.reschedule(
        tripId,
        List.of(
            new ScheduleChangeRequest(moved, START.plusDays(1), null, null),
            new ScheduleChangeRequest(delayed, START, LocalTime.of(10, 0), null),
            new ScheduleChangeRequest(untouched, START, null, null)));

    assertGroupGets(
        itinerary(ActivityLogAction.UPDATED, "Colosseum", "date"),
        itinerary(ActivityLogAction.UPDATED, "Forum", "startTime"));
  }

  @Test
  void joiningTellsTheGroup() throws Exception {
    long invitationId = invite(bob);
    logIn(bob);

    invitationService.respond(invitationId, InvitationStatus.ACCEPTED);

    assertGroupGets(composer.compose(new ParticipantJoinedEvent(tripId, bob.getId(), "Bob")));
  }

  @Test
  void joiningStillSendsTheNewParticipantThePrivateInvite() throws Exception {
    String link = "https://t.me/+stored";
    Trip trip = trip();
    trip.setTelegramInviteLink(link);
    tripRepository.save(trip);
    bob.setTelegramUserId(BOB_TELEGRAM);
    bob = userRepository.save(bob);
    long invitationId = invite(bob);
    logIn(bob);

    invitationService.respond(invitationId, InvitationStatus.ACCEPTED);

    assertThat(bot.waitForMessages(2, ARRIVAL_MILLIS)).isTrue();
    assertThat(bot.waitForMessages(3, SILENCE_MILLIS)).isFalse();
    assertThat(bot.sent())
        .containsExactlyInAnyOrder(
            new StubTelegramBot.Sent(
                BOB_TELEGRAM, inviteComposer.compose(tripId, new GroupInvite("Rome", link))),
            new StubTelegramBot.Sent(
                CHAT_ID, composer.compose(new ParticipantJoinedEvent(tripId, bob.getId(), "Bob"))));
  }

  @Test
  void leavingTellsTheGroup() throws Exception {
    join(bob);
    logIn(bob);

    participantService.remove(tripId, bob.getId());

    assertGroupGets(composer.compose(new ParticipantLeftEvent(tripId, "Bob", null)));
  }

  @Test
  void removingAParticipantTellsTheGroup() throws Exception {
    join(bob);

    participantService.remove(tripId, bob.getId());

    assertGroupGets(composer.compose(new ParticipantLeftEvent(tripId, "Bob", "Ana")));
  }

  @Test
  void aTripWithoutGroupSendsNothing() {
    Trip trip = trip();
    trip.setTelegramGroupId(null);
    tripRepository.save(trip);
    long invitationId = invite(bob);

    tripService.update(tripId, tripRequest("Rome", END.plusDays(2)));
    long id = activityService.create(tripId, activityRequest("Colosseum", null)).id();
    activityService.delete(tripId, id);
    logIn(bob);
    invitationService.respond(invitationId, InvitationStatus.ACCEPTED);
    participantService.remove(tripId, bob.getId());

    assertSilence();
  }

  @Test
  void nothingIsSentBeforeTheChangeIsCommitted() throws Exception {
    transactions.executeWithoutResult(
        status -> {
          activityService.create(tripId, activityRequest("Colosseum", null));
          assertSilence();
        });

    assertGroupGets(itinerary(ActivityLogAction.CREATED, "Colosseum"));
  }

  @Test
  void rolledBackChangesSendNothing() {
    join(bob);

    transactions.executeWithoutResult(
        status -> {
          tripService.update(tripId, tripRequest("Rome", END.plusDays(2)));
          activityService.create(tripId, activityRequest("Colosseum", null));
          participantService.remove(tripId, bob.getId());
          status.setRollbackOnly();
        });

    assertThat(trip().getEndDate()).isEqualTo(END);
    assertThat(participationRepository.count()).isOne();
    assertSilence();
  }
}
