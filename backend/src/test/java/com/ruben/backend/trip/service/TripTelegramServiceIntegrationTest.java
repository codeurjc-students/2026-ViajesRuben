package com.ruben.backend.trip.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.common.security.TripMateUserDetails;
import com.ruben.backend.common.security.TripMateUserDetailsService;
import com.ruben.backend.telegram.dto.Chat;
import com.ruben.backend.telegram.dto.ChatMember;
import com.ruben.backend.telegram.dto.ChatMemberUpdated;
import com.ruben.backend.telegram.dto.Message;
import com.ruben.backend.telegram.dto.TelegramUser;
import com.ruben.backend.telegram.dto.Update;
import com.ruben.backend.trip.dto.TripTelegramStatusDTO;
import com.ruben.backend.trip.entity.Trip;
import com.ruben.backend.trip.repository.TripRepository;
import com.ruben.backend.trip.service.GroupLinkResult.Outcome;
import com.ruben.backend.user.StubTelegramBot;
import com.ruben.backend.user.dto.RegisterRequest;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.repository.UserRepository;
import com.ruben.backend.user.service.UserService;
import java.time.Instant;
import java.time.LocalDate;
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

/** The start-up of this context already runs V4 and lets Hibernate validate the schema. */
@Tag("A4")
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Import({TestcontainersConfiguration.class, StubTelegramBot.Config.class})
class TripTelegramServiceIntegrationTest {

  private static final long TELEGRAM_ID = 555L;
  private static final long CHAT_ID = -4_001L;

  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private TripTelegramService telegramService;
  @Autowired private TripService tripService;
  @Autowired private TripRepository tripRepository;
  @Autowired private UserService userService;
  @Autowired private UserRepository userRepository;
  @Autowired private TripMateUserDetailsService userDetailsService;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private TripTelegramGroupHandler groupHandler;
  @Autowired private TripTelegramReplies replies;
  @Autowired private StubTelegramBot bot;

  private long anaId;
  private long tripId;

  @BeforeEach
  void setUp() {
    databaseCleaner.clear();
    bot.sent().clear();
    anaId = userService.register(new RegisterRequest("Ana", "ana@example.com", "secret-pass")).id();
    User ana = userRepository.findById(anaId).orElseThrow();
    ana.setTelegramUserId(TELEGRAM_ID);
    userRepository.save(ana);
    tripId =
        tripRepository
            .save(
                new Trip(ana, "Rome", "Rome", LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17)))
            .getId();
    logIn(anaId);
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  private void logIn(long id) {
    TripMateUserDetails details = userDetailsService.loadUserById(id);
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                details, null, details.getAuthorities()));
  }

  private Trip trip() {
    return tripRepository.findById(tripId).orElseThrow();
  }

  private String newCode() {
    telegramService.createGroupLink(tripId);
    return trip().getTelegramGroupCode();
  }

  /** The bot has no logged-in user. */
  private Outcome linkAsTheBot(String code, long chatId) {
    SecurityContextHolder.clearContext();
    Outcome outcome = telegramService.linkGroup(code, TELEGRAM_ID, chatId).outcome();
    logIn(anaId);
    return outcome;
  }

  @Test
  void versionFourAddsTheColumnsWithTheirUniqueKeys() {
    assertThat(
            jdbcTemplate.queryForObject(
                "select success from flyway_schema_history where version = '4'", Boolean.class))
        .isTrue();
    assertThat(
            jdbcTemplate.queryForList(
                "select column_name from information_schema.statistics"
                    + " where table_schema = database() and table_name = 'trip'"
                    + " and non_unique = 0 and column_name like 'telegram%'",
                String.class))
        .containsExactlyInAnyOrder("telegram_group_id", "telegram_group_code");
  }

  @Test
  void theCodeOfTheLinkLinksTheGroupAndIsCleared() {
    String code = newCode();

    assertThat(linkAsTheBot(code, CHAT_ID)).isEqualTo(Outcome.LINKED);

    assertThat(trip().getTelegramGroupId()).isEqualTo(CHAT_ID);
    assertThat(trip().getTelegramGroupCode()).isNull();
    assertThat(trip().getTelegramGroupCodeExpiresAt()).isNull();
    assertThat(linkAsTheBot(code, CHAT_ID)).isEqualTo(Outcome.INVALID);
    assertThat(telegramService.getStatus(tripId))
        .isEqualTo(new TripTelegramStatusDTO(true, true, true));
  }

  @Test
  void anExpiredCodeLinksNothing() {
    String code = newCode();
    Trip trip = trip();
    trip.setTelegramGroupCodeExpiresAt(Instant.now().minusSeconds(1));
    tripRepository.save(trip);

    assertThat(linkAsTheBot(code, CHAT_ID)).isEqualTo(Outcome.INVALID);
    assertThat(trip().getTelegramGroupId()).isNull();
  }

  @Test
  void theInviteLinkFollowsTheGroupThroughMigrationAndUnlinking() {
    linkAsTheBot(newCode(), CHAT_ID);
    assertThat(telegramService.needsInviteLink(CHAT_ID)).isTrue();

    telegramService.storeInviteLink(CHAT_ID, "https://t.me/+abc", true);
    assertThat(telegramService.needsInviteLink(CHAT_ID)).isFalse();

    telegramService.migrateGroup(CHAT_ID, -1_000_000_004_001L);
    assertThat(trip().getTelegramGroupId()).isEqualTo(-1_000_000_004_001L);
    assertThat(trip().getTelegramInviteLink()).isNull();
    assertThat(telegramService.needsInviteLink(-1_000_000_004_001L)).isTrue();

    telegramService.unlinkGroup(-1_000_000_004_001L);
    assertThat(trip().getTelegramGroupId()).isNull();
  }

  private void botReceives(Message message, ChatMemberUpdated myChatMember) {
    SecurityContextHolder.clearContext(); // The bot has no logged-in user.
    groupHandler.handle(new Update(1, message, myChatMember));
    logIn(anaId);
  }

  private void creatorSendsStart(String code) {
    TelegramUser ana = new TelegramUser(TELEGRAM_ID, false, "Ana", null);
    botReceives(
        new Message(
            2,
            new Chat(CHAT_ID, "group", "Rome"),
            ana,
            "/start@" + StubTelegramBot.USERNAME + " " + code,
            null),
        null);
  }

  @Test
  void startWithTheCodeLinksTheGroupStoresItsInviteLinkAndWelcomesIt() {
    creatorSendsStart(newCode());

    assertThat(trip().getTelegramGroupId()).isEqualTo(CHAT_ID);
    assertThat(trip().getTelegramInviteLink()).startsWith("https://t.me/+");
    assertThat(trip().getTelegramGroupCode()).isNull();
    assertThat(bot.sent())
        .containsExactly(new StubTelegramBot.Sent(CHAT_ID, replies.linked("Rome")));
  }

  @Test
  void removingTheBotFromTheGroupUnlinksIt() {
    creatorSendsStart(newCode());

    botReceives(
        null,
        new ChatMemberUpdated(
            new Chat(CHAT_ID, "group", "Rome"), null, new ChatMember("kicked", null)));

    assertThat(trip().getTelegramGroupId()).isNull();
    assertThat(trip().getTelegramInviteLink()).isNull();
  }

  @Test
  void aSupergroupMigrationReplacesTheChatIdAndTheInviteLink() {
    creatorSendsStart(newCode());
    String oldLink = trip().getTelegramInviteLink();

    botReceives(
        new Message(3, new Chat(CHAT_ID, "group", "Rome"), null, null, -1_000_000_004_001L), null);

    assertThat(trip().getTelegramGroupId()).isEqualTo(-1_000_000_004_001L);
    assertThat(trip().getTelegramInviteLink()).startsWith("https://t.me/+").isNotEqualTo(oldLink);
  }

  @Test
  void copyingAPublicTripCopiesNoTelegramField() {
    newCode();
    Trip original = trip();
    original.setTelegramGroupId(CHAT_ID);
    original.setTelegramInviteLink("https://t.me/+abc");
    original.publish();
    tripRepository.save(original);

    long copyId = tripService.copyPublic(tripId, null).id();

    Trip copy = tripRepository.findById(copyId).orElseThrow();
    assertThat(copy.getTelegramGroupId()).isNull();
    assertThat(copy.getTelegramInviteLink()).isNull();
    assertThat(copy.getTelegramGroupCode()).isNull();
    assertThat(copy.getTelegramGroupCodeExpiresAt()).isNull();
  }
}
