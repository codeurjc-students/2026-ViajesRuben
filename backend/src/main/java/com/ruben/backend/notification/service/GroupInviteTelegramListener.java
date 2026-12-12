package com.ruben.backend.notification.service;

import com.ruben.backend.notification.event.GroupInviteLinkStoredEvent;
import com.ruben.backend.notification.event.ParticipantJoinedEvent;
import com.ruben.backend.participation.dto.TelegramRecipient;
import com.ruben.backend.participation.service.ParticipationService;
import com.ruben.backend.telegram.service.TelegramBot;
import com.ruben.backend.trip.dto.GroupInvite;
import com.ruben.backend.trip.service.TripTelegramService;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends the participants the Telegram group of their trip (A5), once the change is committed and in
 * the background: to all of them when the invite link is stored, and to whoever joins later. A
 * message that Telegram refuses only leaves a log line, with the ids and the kind of error, never
 * the link or the text, and does not stop the others. It is not retried.
 */
@Component
public class GroupInviteTelegramListener {

  private static final Logger log = LoggerFactory.getLogger(GroupInviteTelegramListener.class);

  private final TripTelegramService tripTelegramService;
  private final ParticipationService participationService;
  private final GroupInviteComposer composer;
  private final TelegramBot telegramBot;

  public GroupInviteTelegramListener(
      TripTelegramService tripTelegramService,
      ParticipationService participationService,
      GroupInviteComposer composer,
      TelegramBot telegramBot) {
    this.tripTelegramService = tripTelegramService;
    this.participationService = participationService;
    this.composer = composer;
    this.telegramBot = telegramBot;
  }

  @Async
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onGroupInviteLinkStored(GroupInviteLinkStoredEvent event) {
    tripTelegramService
        .findGroupInvite(event.tripId())
        .ifPresent(
            invite ->
                send(
                    event.tripId(),
                    invite,
                    participationService.findTelegramRecipients(event.tripId())));
  }

  @Async
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onParticipantJoined(ParticipantJoinedEvent event) {
    tripTelegramService
        .findGroupInvite(event.tripId())
        .ifPresent(
            invite ->
                participationService
                    .findTelegramRecipient(event.tripId(), event.userId())
                    .ifPresent(recipient -> send(event.tripId(), invite, List.of(recipient))));
  }

  private void send(Long tripId, GroupInvite invite, List<TelegramRecipient> recipients) {
    String text = composer.compose(tripId, invite);
    for (TelegramRecipient recipient : recipients) {
      try {
        telegramBot.sendMessage(recipient.telegramUserId(), text);
        log.info(
            "Telegram invite of trip {} to user {} handed to the bot", tripId, recipient.userId());
      } catch (RuntimeException e) {
        log.warn(
            "Telegram invite of trip {} to user {} not sent ({})",
            tripId,
            recipient.userId(),
            e.getClass().getSimpleName());
      }
    }
  }
}
