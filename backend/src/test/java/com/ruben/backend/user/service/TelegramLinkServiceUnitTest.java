package com.ruben.backend.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ruben.backend.common.error.ForbiddenException;
import com.ruben.backend.common.error.ResourceNotFoundException;
import com.ruben.backend.common.error.TelegramUnavailableException;
import com.ruben.backend.common.security.AdminProperties;
import com.ruben.backend.image.service.ImageService;
import com.ruben.backend.telegram.service.TelegramBot;
import com.ruben.backend.user.UserTestData;
import com.ruben.backend.user.dto.TelegramLinkDTO;
import com.ruben.backend.user.dto.TelegramStatusDTO;
import com.ruben.backend.user.dto.UserDTO;
import com.ruben.backend.user.entity.Role;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.entity.UserStatus;
import com.ruben.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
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
import org.springframework.security.crypto.password.PasswordEncoder;

@Tag("A3")
@ExtendWith(MockitoExtension.class)
class TelegramLinkServiceUnitTest {

  private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
  private static final long TELEGRAM_ID = 555L;

  @Mock private UserRepository userRepository;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private AuthService authService;
  @Mock private ImageService imageService;
  @Mock private TelegramBot telegramBot;

  private TelegramLinkService service;

  @BeforeEach
  void setUp() {
    // A real UserService, so that the 404, 403 and administrator rules are the real ones.
    UserService userService =
        new UserService(
            userRepository,
            passwordEncoder,
            new AdminProperties("admin@tripmate.com", "Admin", "unused"),
            authService,
            imageService);
    service =
        new TelegramLinkService(
            userRepository, userService, telegramBot, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  private static User ana() {
    return UserTestData.user(7L, "ana@example.com", Role.USER, UserStatus.ACTIVE);
  }

  private void logIn(long id) {
    when(authService.getCurrentUser())
        .thenReturn(new UserDTO(id, "x", "x@example.com", Role.USER, null, null));
  }

  private User loggedInAna() {
    User ana = ana();
    when(userRepository.findById(7L)).thenReturn(Optional.of(ana));
    logIn(7L);
    return ana;
  }

  private void botEnabled() {
    when(telegramBot.username()).thenReturn(Optional.of("tripmate_bot"));
  }

  private User anaWithCode(String code, Instant expiresAt) {
    User ana = ana();
    ana.setTelegramLinkToken(code);
    ana.setTelegramLinkExpiresAt(expiresAt);
    when(userRepository.findByTelegramLinkToken(code)).thenReturn(Optional.of(ana));
    return ana;
  }

  @Test
  void theLinkHoldsANewUrlSafeCodeValidForFifteenMinutes() {
    User ana = loggedInAna();
    botEnabled();

    TelegramLinkDTO link = service.createLink(7L);

    String code = ana.getTelegramLinkToken();
    assertThat(code).matches("[A-Za-z0-9_-]{43}");
    assertThat(link.url()).isEqualTo("https://t.me/tripmate_bot?start=" + code);
    assertThat(link.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
    assertThat(ana.getTelegramLinkExpiresAt()).isEqualTo(link.expiresAt());
    verify(userRepository).save(ana);
  }

  @Test
  void aNewCodeReplacesThePreviousOne() {
    User ana = loggedInAna();
    botEnabled();

    service.createLink(7L);
    String first = ana.getTelegramLinkToken();
    service.createLink(7L);

    assertThat(ana.getTelegramLinkToken()).isNotEqualTo(first);
  }

  @Test
  void noLinkIsCreatedWhenTheBotIsOff() {
    User ana = loggedInAna();
    when(telegramBot.username()).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.createLink(7L))
        .isInstanceOf(TelegramUnavailableException.class);
    assertThat(ana.getTelegramLinkToken()).isNull();
    verify(userRepository, never()).save(ana);
  }

  @Test
  void theStatusSaysIfTheBotIsOnAndTheUserConnected() {
    User ana = loggedInAna();
    botEnabled();
    assertThat(service.getStatus(7L)).isEqualTo(new TelegramStatusDTO(true, false));

    ana.setTelegramUserId(TELEGRAM_ID);
    assertThat(service.getStatus(7L)).isEqualTo(new TelegramStatusDTO(true, true));
  }

  @Test
  void disconnectingClearsTheAccountAndThePendingCode() {
    User ana = loggedInAna();
    ana.setTelegramUserId(TELEGRAM_ID);
    ana.setTelegramLinkToken("pending");
    ana.setTelegramLinkExpiresAt(NOW);

    service.disconnect(7L);
    service.disconnect(7L);

    assertThat(ana.getTelegramUserId()).isNull();
    assertThat(ana.getTelegramLinkToken()).isNull();
    assertThat(ana.getTelegramLinkExpiresAt()).isNull();
  }

  @Test
  void aMissingUserIsNotFoundAndAnotherUsersProfileIsForbidden() {
    when(userRepository.findById(99L)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.getStatus(99L)).isInstanceOf(ResourceNotFoundException.class);

    when(userRepository.findById(7L)).thenReturn(Optional.of(ana()));
    logIn(8L);
    assertThatThrownBy(() -> service.createLink(7L)).isInstanceOf(ForbiddenException.class);
    assertThatThrownBy(() -> service.disconnect(7L)).isInstanceOf(ForbiddenException.class);
    verifyNoInteractions(telegramBot);
  }

  @Test
  void theAdministratorHasNoTelegramConnection() {
    User admin = UserTestData.user(1L, "admin@tripmate.com", Role.ADMIN, UserStatus.ACTIVE);
    when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
    logIn(1L);

    assertThatThrownBy(() -> service.getStatus(1L)).isInstanceOf(ForbiddenException.class);
    assertThatThrownBy(() -> service.createLink(1L)).isInstanceOf(ForbiddenException.class);
    assertThatThrownBy(() -> service.disconnect(1L)).isInstanceOf(ForbiddenException.class);
  }

  @Test
  void aValidCodeConnectsTheAccountAndIsSpent() {
    User ana = anaWithCode("good-code", NOW.plusSeconds(1));

    assertThat(service.link("good-code", TELEGRAM_ID)).isEqualTo(LinkResult.CONNECTED);

    assertThat(ana.getTelegramUserId()).isEqualTo(TELEGRAM_ID);
    assertThat(ana.getTelegramLinkToken()).isNull();
    assertThat(ana.getTelegramLinkExpiresAt()).isNull();
    verify(userRepository).save(ana);
  }

  @Test
  void anExpiredCodeChangesNothing() {
    User ana = anaWithCode("old-code", NOW);

    assertThat(service.link("old-code", TELEGRAM_ID)).isEqualTo(LinkResult.INVALID);

    assertThat(ana.getTelegramUserId()).isNull();
    assertThat(ana.getTelegramLinkToken()).isEqualTo("old-code");
    verify(userRepository, never()).save(ana);
  }

  @Test
  void anUnknownOrAlreadyUsedCodeIsInvalid() {
    when(userRepository.findByTelegramLinkToken("used-code")).thenReturn(Optional.empty());

    assertThat(service.link("used-code", TELEGRAM_ID)).isEqualTo(LinkResult.INVALID);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(
      strings = {
        "with space",
        "semi;colon",
        "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
      })
  void somethingThatCannotBeACodeIsNotEvenSearched(String code) {
    assertThat(service.link(code, TELEGRAM_ID)).isEqualTo(LinkResult.INVALID);
    verifyNoInteractions(userRepository);
  }

  @Test
  void aBlockedUserCannotConnect() {
    User ana = anaWithCode("good-code", NOW.plusSeconds(60));
    ana.setStatus(UserStatus.BLOCKED);

    assertThat(service.link("good-code", TELEGRAM_ID)).isEqualTo(LinkResult.BLOCKED);
    assertThat(ana.getTelegramUserId()).isNull();
  }

  @Test
  void aTelegramAccountOfAnotherUserIsNotMoved() {
    User ana = anaWithCode("good-code", NOW.plusSeconds(60));
    when(userRepository.existsByTelegramUserIdAndIdNot(TELEGRAM_ID, 7L)).thenReturn(true);

    assertThat(service.link("good-code", TELEGRAM_ID)).isEqualTo(LinkResult.ALREADY_LINKED);

    assertThat(ana.getTelegramUserId()).isNull();
    verify(userRepository, never()).save(ana);
  }
}
