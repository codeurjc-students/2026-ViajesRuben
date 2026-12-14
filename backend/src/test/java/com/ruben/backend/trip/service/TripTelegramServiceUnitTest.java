package com.ruben.backend.trip.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ruben.backend.common.error.ConflictException;
import com.ruben.backend.common.error.ForbiddenException;
import com.ruben.backend.common.error.ResourceNotFoundException;
import com.ruben.backend.common.error.TelegramUnavailableException;
import com.ruben.backend.notification.event.GroupInviteLinkStoredEvent;
import com.ruben.backend.participation.service.ParticipationService;
import com.ruben.backend.telegram.service.TelegramBot;
import com.ruben.backend.trip.dto.GroupInvite;
import com.ruben.backend.trip.dto.TripTelegramLinkDTO;
import com.ruben.backend.trip.dto.TripTelegramStatusDTO;
import com.ruben.backend.trip.entity.Trip;
import com.ruben.backend.trip.repository.TripRepository;
import com.ruben.backend.trip.service.GroupLinkResult.Outcome;
import com.ruben.backend.user.UserTestData;
import com.ruben.backend.user.dto.UserDTO;
import com.ruben.backend.user.entity.Role;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.entity.UserStatus;
import com.ruben.backend.user.service.AuthService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

@Tag("A4")
@ExtendWith(MockitoExtension.class)
class TripTelegramServiceUnitTest {

  private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
  private static final long TELEGRAM_ID = 555L;
  private static final long CHAT_ID = -1001L;
  private static final String CODE = "the-code";

  @Mock private TripRepository tripRepository;
  @Mock private AuthService authService;
  @Mock private ParticipationService participationService;
  @Mock private TelegramBot telegramBot;
  @Mock private ApplicationEventPublisher eventPublisher;

  private TripTelegramService service;
  private User ana;
  private Trip trip;

  @BeforeEach
  void setUp() {
    // A real TripAccessService, so that the 404, 403 and administrator rules are the real ones.
    TripAccessService accessService =
        new TripAccessService(tripRepository, authService, participationService);
    service =
        new TripTelegramService(
            tripRepository,
            accessService,
            telegramBot,
            eventPublisher,
            Clock.fixed(NOW, ZoneOffset.UTC));
    ana = UserTestData.user(7L, "ana@example.com", Role.USER, UserStatus.ACTIVE);
    ana.setTelegramUserId(TELEGRAM_ID);
    trip = new Trip(ana, "Rome", "Rome", LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17));
    ReflectionTestUtils.setField(trip, "id", 1L);
  }

  private void logIn(long id, Role role) {
    when(tripRepository.findById(1L)).thenReturn(Optional.of(trip));
    when(authService.getCurrentUser())
        .thenReturn(new UserDTO(id, "x", "x@example.com", role, null, null));
  }

  private void logInAsCreator() {
    logIn(7L, Role.USER);
  }

  private void botEnabled() {
    when(telegramBot.username()).thenReturn(Optional.of("tripmate_bot"));
  }

  private void tripWithCode(Instant expiresAt) {
    trip.setTelegramGroupCode(CODE);
    trip.setTelegramGroupCodeExpiresAt(expiresAt);
    when(tripRepository.findByTelegramGroupCode(CODE)).thenReturn(Optional.of(trip));
  }

  private void assertNothingLinked() {
    verify(tripRepository, never()).save(any());
  }

  private static String codeOf(TripTelegramLinkDTO link) {
    return link.url().replaceAll(".*startgroup=([^&]*).*", "$1");
  }

  @Test
  void theLinkAddsTheBotToAGroupWithTheCodeAndTheInviteRight() {
    logInAsCreator();
    botEnabled();

    TripTelegramLinkDTO link = service.createGroupLink(1L);

    String code = trip.getTelegramGroupCode();
    assertThat(code).matches("[A-Za-z0-9_-]{43}");
    assertThat(link.url())
        .isEqualTo("https://t.me/tripmate_bot?startgroup=" + code + "&admin=invite_users");
    assertThat(link.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
    assertThat(trip.getTelegramGroupCodeExpiresAt()).isEqualTo(link.expiresAt());
    verify(tripRepository).save(trip);
  }

  @Test
  void aNewLinkReplacesTheCodeOfThePreviousOne() {
    logInAsCreator();
    botEnabled();

    String first = codeOf(service.createGroupLink(1L));
    String second = codeOf(service.createGroupLink(1L));

    assertThat(second).isNotEqualTo(first).isEqualTo(trip.getTelegramGroupCode());
  }

  @Test
  void withoutBotThereIsNoLink() {
    logInAsCreator();
    when(telegramBot.username()).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.createGroupLink(1L))
        .isInstanceOf(TelegramUnavailableException.class);
    assertNothingLinked();
  }

  @Test
  void aCreatorWithoutTelegramGetsAConflict() {
    logInAsCreator();
    botEnabled();
    ana.setTelegramUserId(null);

    assertThatThrownBy(() -> service.createGroupLink(1L)).isInstanceOf(ConflictException.class);
    assertNothingLinked();
  }

  @Test
  void aTripWithAGroupGetsAConflict() {
    logInAsCreator();
    botEnabled();
    trip.setTelegramGroupId(CHAT_ID);

    assertThatThrownBy(() -> service.createGroupLink(1L)).isInstanceOf(ConflictException.class);
    assertNothingLinked();
  }

  @Test
  void aMissingTripIsNotFound() {
    when(tripRepository.findById(1L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.createGroupLink(1L))
        .isInstanceOf(ResourceNotFoundException.class);
    assertThatThrownBy(() -> service.getStatus(1L)).isInstanceOf(ResourceNotFoundException.class);
    verifyNoInteractions(telegramBot);
  }

  @ParameterizedTest
  @ValueSource(strings = {"USER", "ADMIN"})
  void onlyTheCreatorMayUseTheGroupNotEvenTheAdministrator(String role) {
    logIn(8L, Role.valueOf(role));

    assertThatThrownBy(() -> service.createGroupLink(1L)).isInstanceOf(ForbiddenException.class);
    assertThatThrownBy(() -> service.getStatus(1L)).isInstanceOf(ForbiddenException.class);
    verifyNoInteractions(telegramBot);
  }

  @Test
  void theStatusSaysWhatTheTripAndItsCreatorHave() {
    logInAsCreator();
    botEnabled();

    assertThat(service.getStatus(1L)).isEqualTo(new TripTelegramStatusDTO(true, true, false));

    trip.setTelegramGroupId(CHAT_ID);
    assertThat(service.getStatus(1L)).isEqualTo(new TripTelegramStatusDTO(true, true, true));

    ana.setTelegramUserId(null);
    when(telegramBot.username()).thenReturn(Optional.empty());
    assertThat(service.getStatus(1L)).isEqualTo(new TripTelegramStatusDTO(false, false, true));
  }

  @Test
  void theCodeFromTheCreatorLinksTheGroupAndIsSpent() {
    tripWithCode(NOW.plusSeconds(1));

    GroupLinkResult result = service.linkGroup(CODE, TELEGRAM_ID, CHAT_ID);

    assertThat(result).isEqualTo(new GroupLinkResult(Outcome.LINKED, 1L, "Rome"));
    assertThat(trip.getTelegramGroupId()).isEqualTo(CHAT_ID);
    assertThat(trip.getTelegramGroupCode()).isNull();
    assertThat(trip.getTelegramGroupCodeExpiresAt()).isNull();
    verify(tripRepository).save(trip);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"not a code"})
  void aTextThatCannotBeACodeIsInvalid(String code) {
    assertThat(service.linkGroup(code, TELEGRAM_ID, CHAT_ID).outcome()).isEqualTo(Outcome.INVALID);
    verifyNoInteractions(tripRepository);
  }

  @Test
  void anUnknownOrAlreadyUsedCodeIsInvalid() {
    when(tripRepository.findByTelegramGroupCode(CODE)).thenReturn(Optional.empty());

    assertThat(service.linkGroup(CODE, TELEGRAM_ID, CHAT_ID).outcome()).isEqualTo(Outcome.INVALID);
    assertNothingLinked();
  }

  @Test
  void anExpiredCodeIsInvalid() {
    tripWithCode(NOW);

    assertThat(service.linkGroup(CODE, TELEGRAM_ID, CHAT_ID).outcome()).isEqualTo(Outcome.INVALID);
    assertNothingLinked();
  }

  @Test
  void anotherTelegramUserCannotLinkTheGroup() {
    tripWithCode(NOW.plusSeconds(1));

    assertThat(service.linkGroup(CODE, 999L, CHAT_ID).outcome()).isEqualTo(Outcome.NOT_CREATOR);
    assertNothingLinked();
  }

  @Test
  void aCreatorWhoDisconnectedTelegramCannotLinkTheGroup() {
    tripWithCode(NOW.plusSeconds(1));
    ana.setTelegramUserId(null);

    assertThat(service.linkGroup(CODE, TELEGRAM_ID, CHAT_ID).outcome())
        .isEqualTo(Outcome.NOT_CREATOR);
    assertNothingLinked();
  }

  @Test
  void aTripKeepsItsOnlyGroup() {
    tripWithCode(NOW.plusSeconds(1));
    trip.setTelegramGroupId(-5L);

    assertThat(service.linkGroup(CODE, TELEGRAM_ID, CHAT_ID).outcome())
        .isEqualTo(Outcome.TRIP_HAS_GROUP);
    assertThat(trip.getTelegramGroupId()).isEqualTo(-5L);
    assertNothingLinked();
  }

  @Test
  void aGroupBelongsToOneTripOnly() {
    tripWithCode(NOW.plusSeconds(1));
    when(tripRepository.existsByTelegramGroupId(CHAT_ID)).thenReturn(true);

    assertThat(service.linkGroup(CODE, TELEGRAM_ID, CHAT_ID).outcome())
        .isEqualTo(Outcome.GROUP_IN_USE);
    assertThat(trip.getTelegramGroupId()).isNull();
    assertNothingLinked();
  }

  @Test
  void theInviteLinkIsStoredOnTheTripOfTheGroup() {
    trip.setTelegramGroupId(CHAT_ID);
    when(tripRepository.findByTelegramGroupId(CHAT_ID)).thenReturn(Optional.of(trip));

    service.storeInviteLink(CHAT_ID, "https://t.me/+abc", true);

    assertThat(trip.getTelegramInviteLink()).isEqualTo("https://t.me/+abc");
    verify(tripRepository).save(trip);
  }

  @Test
  @Tag("A5")
  void aStoredLinkThatTheParticipantsNeedIsAnnounced() {
    trip.setTelegramGroupId(CHAT_ID);
    when(tripRepository.findByTelegramGroupId(CHAT_ID)).thenReturn(Optional.of(trip));

    service.storeInviteLink(CHAT_ID, "https://t.me/+abc", true);

    verify(eventPublisher).publishEvent(new GroupInviteLinkStoredEvent(1L));
  }

  @Test
  @Tag("A5")
  void aLinkStoredAfterAMigrationIsNotAnnounced() {
    trip.setTelegramGroupId(CHAT_ID);
    when(tripRepository.findByTelegramGroupId(CHAT_ID)).thenReturn(Optional.of(trip));

    service.storeInviteLink(CHAT_ID, "https://t.me/+abc", false);

    verifyNoInteractions(eventPublisher);
  }

  @Test
  @Tag("A5")
  void theGroupInviteOfATripHasItsNameAndLink() {
    trip.setTelegramInviteLink("https://t.me/+abc");
    when(tripRepository.findById(1L)).thenReturn(Optional.of(trip));

    assertThat(service.findGroupInvite(1L)).contains(new GroupInvite("Rome", "https://t.me/+abc"));
  }

  @Test
  @Tag("A5")
  void aMissingTripOrOneWithoutLinkHasNoGroupInvite() {
    when(tripRepository.findById(1L)).thenReturn(Optional.of(trip));

    assertThat(service.findGroupInvite(1L)).isEmpty();
    assertThat(service.findGroupInvite(2L)).isEmpty();
  }

  @Test
  @Tag("A6")
  void theGroupChatOfATripIsFound() {
    trip.setTelegramGroupId(CHAT_ID);
    when(tripRepository.findById(1L)).thenReturn(Optional.of(trip));

    assertThat(service.findGroupChatId(1L)).contains(CHAT_ID);
  }

  @Test
  @Tag("A6")
  void aMissingTripOrOneWithoutGroupHasNoChat() {
    when(tripRepository.findById(1L)).thenReturn(Optional.of(trip));

    assertThat(service.findGroupChatId(1L)).isEmpty();
    assertThat(service.findGroupChatId(2L)).isEmpty();
  }

  @Test
  void aSupergroupMigrationMovesTheGroupAndDropsTheOldInviteLink() {
    trip.setTelegramGroupId(CHAT_ID);
    trip.setTelegramInviteLink("https://t.me/+old");
    when(tripRepository.findByTelegramGroupId(CHAT_ID)).thenReturn(Optional.of(trip));

    service.migrateGroup(CHAT_ID, -2002L);

    assertThat(trip.getTelegramGroupId()).isEqualTo(-2002L);
    assertThat(trip.getTelegramInviteLink()).isNull();
    verify(tripRepository).save(trip);
  }

  @Test
  void unlinkingClearsTheGroupAndItsInviteLink() {
    trip.setTelegramGroupId(CHAT_ID);
    trip.setTelegramInviteLink("https://t.me/+abc");
    when(tripRepository.findByTelegramGroupId(CHAT_ID)).thenReturn(Optional.of(trip));

    service.unlinkGroup(CHAT_ID);

    assertThat(trip.getTelegramGroupId()).isNull();
    assertThat(trip.getTelegramInviteLink()).isNull();
    verify(tripRepository).save(trip);
  }

  @Test
  void aChatThatIsNoTripsGroupChangesNothing() {
    when(tripRepository.findByTelegramGroupId(CHAT_ID)).thenReturn(Optional.empty());

    service.storeInviteLink(CHAT_ID, "https://t.me/+abc", true);
    service.migrateGroup(CHAT_ID, -2002L);
    service.unlinkGroup(CHAT_ID);

    assertNothingLinked();
    verifyNoInteractions(eventPublisher);
  }

  @Test
  void aGroupWithoutInviteLinkNeedsOne() {
    when(tripRepository.existsByTelegramGroupIdAndTelegramInviteLinkIsNull(CHAT_ID))
        .thenReturn(true);

    assertThat(service.needsInviteLink(CHAT_ID)).isTrue();
    assertThat(service.needsInviteLink(-5L)).isFalse();
  }
}
