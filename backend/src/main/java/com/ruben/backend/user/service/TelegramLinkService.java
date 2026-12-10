package com.ruben.backend.user.service;

import com.ruben.backend.common.error.TelegramUnavailableException;
import com.ruben.backend.telegram.service.TelegramBot;
import com.ruben.backend.user.dto.TelegramLinkDTO;
import com.ruben.backend.user.dto.TelegramStatusDTO;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.entity.UserStatus;
import com.ruben.backend.user.repository.UserRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Connects a TripMate account with a Telegram account (A3). The user asks for a one-time link to
 * the bot; the bot receives its code and {@link #link} stores the Telegram id. The code is never
 * logged. The administrator does not take part in trips, so has no Telegram connection.
 */
@Service
public class TelegramLinkService {

  private static final Logger log = LoggerFactory.getLogger(TelegramLinkService.class);

  static final Duration CODE_LIFETIME = Duration.ofMinutes(15);
  private static final int CODE_BYTES = 32;

  /** What Telegram accepts as the `start` parameter. */
  private static final Pattern CODE = Pattern.compile("[A-Za-z0-9_-]{1,64}");

  private static final SecureRandom RANDOM = new SecureRandom();

  private final UserRepository userRepository;
  private final UserService userService;
  private final TelegramBot telegramBot;
  private final Clock clock;

  @Autowired
  public TelegramLinkService(
      UserRepository userRepository, UserService userService, TelegramBot telegramBot) {
    this(userRepository, userService, telegramBot, Clock.systemUTC());
  }

  TelegramLinkService(
      UserRepository userRepository,
      UserService userService,
      TelegramBot telegramBot,
      Clock clock) {
    this.userRepository = userRepository;
    this.userService = userService;
    this.telegramBot = telegramBot;
    this.clock = clock;
  }

  /**
   * @throws com.ruben.backend.common.error.ResourceNotFoundException no user has that id
   * @throws com.ruben.backend.common.error.ForbiddenException another user's profile, or the
   *     administrator
   */
  public TelegramStatusDTO getStatus(Long id) {
    User user = findOwnRegularUser(id);
    return new TelegramStatusDTO(
        telegramBot.username().isPresent(), user.getTelegramUserId() != null);
  }

  /**
   * A new code, which replaces any previous one, inside the link to the bot.
   *
   * @throws TelegramUnavailableException the bot is off
   * @throws com.ruben.backend.common.error.ForbiddenException another user's profile, or the
   *     administrator
   */
  @Transactional
  public TelegramLinkDTO createLink(Long id) {
    User user = findOwnRegularUser(id);
    String botUsername =
        telegramBot
            .username()
            .orElseThrow(() -> new TelegramUnavailableException("Telegram is not available"));
    String code = newCode();
    Instant expiresAt = clock.instant().plus(CODE_LIFETIME).truncatedTo(ChronoUnit.MICROS);
    user.setTelegramLinkToken(code);
    user.setTelegramLinkExpiresAt(expiresAt);
    userRepository.save(user);
    log.info("User {} asked for a Telegram link", user.getId());
    return new TelegramLinkDTO("https://t.me/" + botUsername + "?start=" + code, expiresAt);
  }

  /** Removes the connection and any pending code; doing it when there is none changes nothing. */
  @Transactional
  public void disconnect(Long id) {
    User user = findOwnRegularUser(id);
    user.setTelegramUserId(null);
    clearCode(user);
    userRepository.save(user);
    log.info("User {} disconnected Telegram", user.getId());
  }

  /**
   * Stores the Telegram account on the owner of the code and spends the code. Nothing changes
   * unless the result is {@link LinkResult#CONNECTED}. The caller is the bot, so there is no
   * logged-in user: the code is what identifies them.
   *
   * @throws org.springframework.dao.DataIntegrityViolationException another request connected the
   *     same Telegram account at the same time
   */
  @Transactional
  public LinkResult link(String code, long telegramUserId) {
    if (code == null || !CODE.matcher(code).matches()) {
      return LinkResult.INVALID;
    }
    User user = userRepository.findByTelegramLinkToken(code).orElse(null);
    if (user == null || isExpired(user)) {
      return LinkResult.INVALID;
    }
    if (user.getStatus() == UserStatus.BLOCKED) {
      return LinkResult.BLOCKED;
    }
    if (userRepository.existsByTelegramUserIdAndIdNot(telegramUserId, user.getId())) {
      return LinkResult.ALREADY_LINKED;
    }
    user.setTelegramUserId(telegramUserId);
    clearCode(user);
    userRepository.save(user);
    log.info("User {} connected Telegram", user.getId());
    return LinkResult.CONNECTED;
  }

  private User findOwnRegularUser(Long id) {
    User user = userService.findOwnUser(id);
    UserService.ensureNotAdministrator(user);
    return user;
  }

  private boolean isExpired(User user) {
    Instant expiresAt = user.getTelegramLinkExpiresAt();
    return expiresAt == null || !expiresAt.isAfter(clock.instant());
  }

  private static void clearCode(User user) {
    user.setTelegramLinkToken(null);
    user.setTelegramLinkExpiresAt(null);
  }

  /** 32 random bytes as 43 URL-safe characters. */
  private static String newCode() {
    byte[] bytes = new byte[CODE_BYTES];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
