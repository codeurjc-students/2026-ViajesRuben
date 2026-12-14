package com.ruben.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.common.security.TripMateUserDetails;
import com.ruben.backend.common.security.TripMateUserDetailsService;
import com.ruben.backend.invitation.entity.Invitation;
import com.ruben.backend.invitation.entity.InvitationStatus;
import com.ruben.backend.invitation.repository.InvitationRepository;
import com.ruben.backend.invitation.service.InvitationService;
import com.ruben.backend.participation.entity.Participation;
import com.ruben.backend.participation.repository.ParticipationRepository;
import com.ruben.backend.telegram.dto.Chat;
import com.ruben.backend.telegram.dto.ChatMember;
import com.ruben.backend.telegram.dto.ChatMemberUpdated;
import com.ruben.backend.telegram.dto.Message;
import com.ruben.backend.telegram.dto.TelegramUser;
import com.ruben.backend.telegram.dto.Update;
import com.ruben.backend.trip.dto.GroupInvite;
import com.ruben.backend.trip.entity.Trip;
import com.ruben.backend.trip.repository.TripRepository;
import com.ruben.backend.trip.service.TripTelegramGroupHandler;
import com.ruben.backend.trip.service.TripTelegramService;
import com.ruben.backend.user.StubTelegramBot;
import com.ruben.backend.user.dto.RegisterRequest;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.entity.UserStatus;
import com.ruben.backend.user.repository.UserRepository;
import com.ruben.backend.user.service.UserService;
import java.time.LocalDate;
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
 * The private messages with the group of a trip (A5), with the real database and events and a bot
 * that records what it is asked to send.
 */
@Tag("A5")
@SpringBootTest
@Import({TestcontainersConfiguration.class, StubTelegramBot.Config.class})
class GroupInviteTelegramIntegrationTest {

  private static final long CHAT_ID = -5_001L;
  private static final long ANA_TELEGRAM = 501L;
  private static final long BOB_TELEGRAM = 502L;
  private static final long CARLA_TELEGRAM = 503L;
  private static final long DAN_TELEGRAM = 504L;
  private static final String LINK = "https://t.me/+stored";

  /** Time to wait to be sure that nothing else is sent: the send itself takes milliseconds. */
  private static final long SILENCE_MILLIS = 1500;

  private static final long ARRIVAL_MILLIS = 5000;

  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private UserService userService;
  @Autowired private UserRepository userRepository;
  @Autowired private TripRepository tripRepository;
  @Autowired private ParticipationRepository participationRepository;
  @Autowired private InvitationRepository invitationRepository;
  @Autowired private InvitationService invitationService;
  @Autowired private TripTelegramService telegramService;
  @Autowired private TripTelegramGroupHandler groupHandler;
  @Autowired private TripMateUserDetailsService userDetailsService;
  @Autowired private TransactionTemplate transactions;
  @Autowired private GroupInviteComposer composer;
  @Autowired private StubTelegramBot bot;

  private User ana;
  private long tripId;

  @BeforeEach
  void setUp() {
    databaseCleaner.clear();
    bot.sent().clear();
    ana = newUser("Ana", "ana@example.com", ANA_TELEGRAM);
    tripId =
        tripRepository
            .save(
                new Trip(ana, "Rome", "Rome", LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17)))
            .getId();
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  private User newUser(String name, String email, Long telegramId) {
    long id = userService.register(new RegisterRequest(name, email, "secret-pass")).id();
    User user = userRepository.findById(id).orElseThrow();
    user.setTelegramUserId(telegramId);
    return userRepository.save(user);
  }

  private void join(User user) {
    participationRepository.save(
        new Participation(tripRepository.findById(tripId).orElseThrow(), user));
  }

  private void tripHasGroup(String inviteLink) {
    Trip trip = tripRepository.findById(tripId).orElseThrow();
    trip.setTelegramGroupId(CHAT_ID);
    trip.setTelegramInviteLink(inviteLink);
    tripRepository.save(trip);
  }

  private long invite(User user) {
    Trip trip = tripRepository.findById(tripId).orElseThrow();
    return invitationRepository
        .save(new Invitation(trip, ana, user.getEmail(), user, "token-" + user.getId()))
        .getId();
  }

  private void logIn(User user) {
    TripMateUserDetails details = userDetailsService.loadUserById(user.getId());
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                details, null, details.getAuthorities()));
  }

  private void accept(User user, long invitationId) {
    logIn(user);
    invitationService.respond(invitationId, InvitationStatus.ACCEPTED);
  }

  /** The messages to people: a group has a negative chat id. */
  private List<StubTelegramBot.Sent> privateMessages() {
    return bot.sent().stream().filter(message -> message.chatId() > 0).toList();
  }

  private StubTelegramBot.Sent inviteTo(long telegramId, String inviteLink) {
    return new StubTelegramBot.Sent(
        telegramId, composer.compose(tripId, new GroupInvite("Rome", inviteLink)));
  }

  private String storedLink() {
    return tripRepository.findById(tripId).orElseThrow().getTelegramInviteLink();
  }

  private void creatorLinksTheGroup() {
    logIn(ana);
    telegramService.createGroupLink(tripId);
    String code = tripRepository.findById(tripId).orElseThrow().getTelegramGroupCode();
    SecurityContextHolder.clearContext(); // The bot has no logged-in user.
    TelegramUser sender = new TelegramUser(ANA_TELEGRAM, false, "Ana", null);
    String text = "/start@" + StubTelegramBot.USERNAME + " " + code;
    groupHandler.handle(
        new Update(
            1, new Message(2, new Chat(CHAT_ID, "group", "Rome"), sender, text, null), null));
  }

  private void joinEverybody() {
    join(newUser("Bob", "bob@example.com", BOB_TELEGRAM));
    join(newUser("Carla", "carla@example.com", CARLA_TELEGRAM));
    join(newUser("Eve", "eve@example.com", null));
    User dan = newUser("Dan", "dan@example.com", DAN_TELEGRAM);
    dan.setStatus(UserStatus.BLOCKED);
    join(userRepository.save(dan));
  }

  @Test
  void linkingTheGroupSendsItToEveryConnectedActiveParticipantOnly() throws Exception {
    joinEverybody();

    creatorLinksTheGroup();

    // The welcome in the group and the two private messages; nothing else comes later.
    assertThat(bot.waitForMessages(3, ARRIVAL_MILLIS)).isTrue();
    assertThat(bot.waitForMessages(4, SILENCE_MILLIS)).isFalse();
    assertThat(storedLink()).startsWith("https://t.me/+");
    assertThat(privateMessages())
        .containsExactlyInAnyOrder(
            inviteTo(BOB_TELEGRAM, storedLink()), inviteTo(CARLA_TELEGRAM, storedLink()));
    assertThat(privateMessages().getFirst().text())
        .contains("«Rome»", storedLink(), "https://tripmate.test/trips/" + tripId);
  }

  @Test
  void aPromotionThatCreatesTheMissingLinkSendsIt() throws Exception {
    join(newUser("Bob", "bob@example.com", BOB_TELEGRAM));
    tripHasGroup(null);

    groupHandler.handle(
        new Update(
            1,
            null,
            new ChatMemberUpdated(
                new Chat(CHAT_ID, "supergroup", "Rome"),
                null,
                new ChatMember("administrator", null))));

    assertThat(bot.waitForMessages(1, ARRIVAL_MILLIS)).isTrue();
    assertThat(privateMessages()).containsExactly(inviteTo(BOB_TELEGRAM, storedLink()));
  }

  @Test
  void theLinkCreatedAgainAfterASupergroupMigrationIsNotSent() throws Exception {
    join(newUser("Bob", "bob@example.com", BOB_TELEGRAM));
    tripHasGroup(LINK);

    groupHandler.handle(
        new Update(
            1,
            new Message(3, new Chat(CHAT_ID, "group", "Rome"), null, null, -1_000_000_005_001L),
            null));

    assertThat(storedLink()).startsWith("https://t.me/+").isNotEqualTo(LINK);
    assertThat(bot.waitForMessages(1, SILENCE_MILLIS)).isFalse();
  }

  @Test
  void acceptingAnInvitationSendsTheGroupToThatUserOnly() throws Exception {
    join(newUser("Carla", "carla@example.com", CARLA_TELEGRAM));
    User bob = newUser("Bob", "bob@example.com", BOB_TELEGRAM);
    tripHasGroup(LINK);

    accept(bob, invite(bob));

    // The private invite and the notice of the joining to the group (A6); nothing else.
    assertThat(bot.waitForMessages(2, ARRIVAL_MILLIS)).isTrue();
    assertThat(bot.waitForMessages(3, SILENCE_MILLIS)).isFalse();
    assertThat(privateMessages()).containsExactly(inviteTo(BOB_TELEGRAM, LINK));
  }

  @Test
  void acceptingOnATripWithoutGroupSendsNothing() throws Exception {
    User bob = newUser("Bob", "bob@example.com", BOB_TELEGRAM);

    accept(bob, invite(bob));

    assertThat(bot.waitForMessages(1, SILENCE_MILLIS)).isFalse();
  }

  @Test
  void theMessageIsSentOnlyOnceTheAcceptanceIsCommitted() throws Exception {
    User bob = newUser("Bob", "bob@example.com", BOB_TELEGRAM);
    tripHasGroup(LINK);
    long invitationId = invite(bob);

    transactions.executeWithoutResult(
        status -> {
          accept(bob, invitationId);
          assertSilence();
        });

    assertThat(bot.waitForMessages(2, ARRIVAL_MILLIS)).isTrue();
    assertThat(privateMessages()).containsExactly(inviteTo(BOB_TELEGRAM, LINK));
  }

  @Test
  void aRolledBackAcceptanceSendsNothing() throws Exception {
    User bob = newUser("Bob", "bob@example.com", BOB_TELEGRAM);
    tripHasGroup(LINK);
    long invitationId = invite(bob);

    transactions.executeWithoutResult(
        status -> {
          accept(bob, invitationId);
          status.setRollbackOnly();
        });

    assertThat(participationRepository.count()).isZero();
    assertThat(bot.waitForMessages(1, SILENCE_MILLIS)).isFalse();
  }

  @Test
  void aRolledBackInviteLinkSendsNothing() throws Exception {
    join(newUser("Bob", "bob@example.com", BOB_TELEGRAM));
    tripHasGroup(null);

    transactions.executeWithoutResult(
        status -> {
          telegramService.storeInviteLink(CHAT_ID, LINK, true);
          status.setRollbackOnly();
        });

    assertThat(storedLink()).isNull();
    assertThat(bot.waitForMessages(1, SILENCE_MILLIS)).isFalse();
  }

  private void assertSilence() {
    try {
      assertThat(bot.waitForMessages(1, SILENCE_MILLIS)).isFalse();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }
}
