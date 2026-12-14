package com.ruben.backend.trip.service;

import com.ruben.backend.common.error.ConflictException;
import com.ruben.backend.common.error.TelegramUnavailableException;
import com.ruben.backend.common.security.OneTimeCode;
import com.ruben.backend.notification.event.GroupInviteLinkStoredEvent;
import com.ruben.backend.telegram.service.TelegramBot;
import com.ruben.backend.trip.dto.GroupInvite;
import com.ruben.backend.trip.dto.TripTelegramLinkDTO;
import com.ruben.backend.trip.dto.TripTelegramStatusDTO;
import com.ruben.backend.trip.entity.Trip;
import com.ruben.backend.trip.repository.TripRepository;
import com.ruben.backend.trip.service.GroupLinkResult.Outcome;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The Telegram group of a trip (A4). The creator asks for a one-time link that adds the bot to a
 * group; the bot receives its code there and {@link #linkGroup} stores the chat id. The code is
 * never logged. This service never calls Telegram: the bot's handler does, outside the
 * transactions.
 */
@Service
public class TripTelegramService {

  private static final Logger log = LoggerFactory.getLogger(TripTelegramService.class);

  static final Duration CODE_LIFETIME = Duration.ofMinutes(15);

  /** The only administrator right the bot needs: creating the invite link. */
  private static final String ADMIN_RIGHTS = "invite_users";

  private final TripRepository tripRepository;
  private final TripAccessService tripAccessService;
  private final TelegramBot telegramBot;
  private final ApplicationEventPublisher eventPublisher;
  private final Clock clock;

  @Autowired
  public TripTelegramService(
      TripRepository tripRepository,
      TripAccessService tripAccessService,
      TelegramBot telegramBot,
      ApplicationEventPublisher eventPublisher) {
    this(tripRepository, tripAccessService, telegramBot, eventPublisher, Clock.systemUTC());
  }

  TripTelegramService(
      TripRepository tripRepository,
      TripAccessService tripAccessService,
      TelegramBot telegramBot,
      ApplicationEventPublisher eventPublisher,
      Clock clock) {
    this.tripRepository = tripRepository;
    this.tripAccessService = tripAccessService;
    this.telegramBot = telegramBot;
    this.eventPublisher = eventPublisher;
    this.clock = clock;
  }

  /**
   * @throws com.ruben.backend.common.error.ResourceNotFoundException no trip has that id
   * @throws com.ruben.backend.common.error.ForbiddenException the user is not its creator
   */
  @Transactional(readOnly = true)
  public TripTelegramStatusDTO getStatus(Long tripId) {
    Trip trip = tripAccessService.findForWrite(tripId);
    return new TripTelegramStatusDTO(
        telegramBot.username().isPresent(),
        trip.getCreator().getTelegramUserId() != null,
        trip.getTelegramGroupId() != null);
  }

  /**
   * A new code, which replaces any previous one, inside the link that adds the bot to a group.
   *
   * @throws com.ruben.backend.common.error.ResourceNotFoundException no trip has that id
   * @throws com.ruben.backend.common.error.ForbiddenException the user is not its creator
   * @throws TelegramUnavailableException the bot is off
   * @throws ConflictException the creator has not connected Telegram, or the trip has a group
   */
  @Transactional
  public TripTelegramLinkDTO createGroupLink(Long tripId) {
    Trip trip = tripAccessService.findForWrite(tripId);
    String botUsername =
        telegramBot
            .username()
            .orElseThrow(() -> new TelegramUnavailableException("Telegram is not available"));
    if (trip.getCreator().getTelegramUserId() == null) {
      throw new ConflictException("Connect your Telegram account first");
    }
    if (trip.getTelegramGroupId() != null) {
      throw new ConflictException("The trip already has a Telegram group");
    }
    String code = OneTimeCode.generate();
    Instant expiresAt = clock.instant().plus(CODE_LIFETIME).truncatedTo(ChronoUnit.MICROS);
    trip.setTelegramGroupCode(code);
    trip.setTelegramGroupCodeExpiresAt(expiresAt);
    tripRepository.save(trip);
    log.info("Trip {}: link to create its Telegram group asked for", trip.getId());
    String url = "https://t.me/" + botUsername + "?startgroup=" + code + "&admin=" + ADMIN_RIGHTS;
    return new TripTelegramLinkDTO(url, expiresAt);
  }

  /**
   * Makes the chat the group of the trip that owns the code, and spends the code. Nothing changes
   * unless the outcome is {@link Outcome#LINKED}. The caller is the bot, so there is no logged-in
   * user: the code says which trip and the Telegram id says who is asking.
   *
   * @throws org.springframework.dao.DataIntegrityViolationException another request linked the same
   *     chat at the same time
   */
  @Transactional
  public GroupLinkResult linkGroup(String code, long telegramUserId, long chatId) {
    if (!OneTimeCode.isWellFormed(code)) {
      return GroupLinkResult.failed(Outcome.INVALID);
    }
    Trip trip = tripRepository.findByTelegramGroupCode(code).orElse(null);
    if (trip == null || isExpired(trip)) {
      return GroupLinkResult.failed(Outcome.INVALID);
    }
    if (!Objects.equals(trip.getCreator().getTelegramUserId(), telegramUserId)) {
      return GroupLinkResult.failed(Outcome.NOT_CREATOR);
    }
    if (trip.getTelegramGroupId() != null) {
      return GroupLinkResult.failed(Outcome.TRIP_HAS_GROUP);
    }
    if (tripRepository.existsByTelegramGroupId(chatId)) {
      return GroupLinkResult.failed(Outcome.GROUP_IN_USE);
    }
    trip.setTelegramGroupId(chatId);
    trip.setTelegramGroupCode(null);
    trip.setTelegramGroupCodeExpiresAt(null);
    tripRepository.save(trip);
    log.info("Trip {} linked to a Telegram group", trip.getId());
    return new GroupLinkResult(Outcome.LINKED, trip.getId(), trip.getName());
  }

  /** Whether the chat is a trip's group that still has no invite link. */
  @Transactional(readOnly = true)
  public boolean needsInviteLink(long chatId) {
    return tripRepository.existsByTelegramGroupIdAndTelegramInviteLinkIsNull(chatId);
  }

  /** The chat id of the trip's group; empty if the trip does not exist or has no group. */
  @Transactional(readOnly = true)
  public Optional<Long> findGroupChatId(Long tripId) {
    return tripRepository.findById(tripId).map(Trip::getTelegramGroupId);
  }

  /**
   * The name and invite link of the trip's group; empty if the trip does not exist or has no link.
   */
  @Transactional(readOnly = true)
  public Optional<GroupInvite> findGroupInvite(Long tripId) {
    return tripRepository
        .findById(tripId)
        .filter(trip -> trip.getTelegramInviteLink() != null)
        .map(trip -> new GroupInvite(trip.getName(), trip.getTelegramInviteLink()));
  }

  /**
   * Does nothing if no trip has that group.
   *
   * @param notifyParticipants whether the participants must get the link (A5); not when it is
   *     created again after a supergroup migration, because they are already in the group
   */
  @Transactional
  public void storeInviteLink(long chatId, String inviteLink, boolean notifyParticipants) {
    tripRepository
        .findByTelegramGroupId(chatId)
        .ifPresent(
            trip -> {
              trip.setTelegramInviteLink(inviteLink);
              tripRepository.save(trip);
              log.info("Trip {}: invite link of its Telegram group stored", trip.getId());
              if (notifyParticipants) {
                eventPublisher.publishEvent(new GroupInviteLinkStoredEvent(trip.getId()));
              }
            });
  }

  /**
   * The group became a supergroup, which has another chat id. The stored invite link is dropped,
   * because the one of the old group stops working. Does nothing if no trip has the old group.
   */
  @Transactional
  public void migrateGroup(long oldChatId, long newChatId) {
    tripRepository
        .findByTelegramGroupId(oldChatId)
        .ifPresent(
            trip -> {
              trip.setTelegramGroupId(newChatId);
              trip.setTelegramInviteLink(null);
              tripRepository.save(trip);
              log.info("Trip {}: its Telegram group became a supergroup", trip.getId());
            });
  }

  /** The bot left the group: the trip has none now. Does nothing if no trip has that group. */
  @Transactional
  public void unlinkGroup(long chatId) {
    tripRepository
        .findByTelegramGroupId(chatId)
        .ifPresent(
            trip -> {
              trip.setTelegramGroupId(null);
              trip.setTelegramInviteLink(null);
              tripRepository.save(trip);
              log.info("Trip {} unlinked from its Telegram group", trip.getId());
            });
  }

  private boolean isExpired(Trip trip) {
    Instant expiresAt = trip.getTelegramGroupCodeExpiresAt();
    return expiresAt == null || !expiresAt.isAfter(clock.instant());
  }
}
