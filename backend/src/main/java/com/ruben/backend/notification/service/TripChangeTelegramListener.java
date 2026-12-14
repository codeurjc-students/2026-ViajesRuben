package com.ruben.backend.notification.service;

import com.ruben.backend.notification.event.ItineraryChangedEvent;
import com.ruben.backend.notification.event.ParticipantJoinedEvent;
import com.ruben.backend.notification.event.ParticipantLeftEvent;
import com.ruben.backend.notification.event.TripDatesChangedEvent;
import com.ruben.backend.telegram.service.TelegramBot;
import com.ruben.backend.trip.service.TripTelegramService;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Tells the Telegram group of a trip that its dates, itinerary or participants changed (A6), one
 * message per change, once it is committed and in the background. A trip without a group gets
 * nothing. A failure only leaves a log line with the trip id and the kind of error, never the text,
 * and is not retried.
 */
@Component
public class TripChangeTelegramListener {

  private static final Logger log = LoggerFactory.getLogger(TripChangeTelegramListener.class);

  private final TripTelegramService tripTelegramService;
  private final TripChangeComposer composer;
  private final TelegramBot telegramBot;

  public TripChangeTelegramListener(
      TripTelegramService tripTelegramService,
      TripChangeComposer composer,
      TelegramBot telegramBot) {
    this.tripTelegramService = tripTelegramService;
    this.composer = composer;
    this.telegramBot = telegramBot;
  }

  @Async
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onTripDatesChanged(TripDatesChangedEvent event) {
    send(event.tripId(), () -> composer.compose(event));
  }

  @Async
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onItineraryChanged(ItineraryChangedEvent event) {
    send(event.tripId(), () -> composer.compose(event));
  }

  @Async
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onParticipantJoined(ParticipantJoinedEvent event) {
    send(event.tripId(), () -> composer.compose(event));
  }

  @Async
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onParticipantLeft(ParticipantLeftEvent event) {
    send(event.tripId(), () -> composer.compose(event));
  }

  private void send(Long tripId, Supplier<String> text) {
    try {
      tripTelegramService
          .findGroupChatId(tripId)
          .ifPresent(
              chatId -> {
                telegramBot.sendMessage(chatId, text.get());
                log.info("Change of trip {} handed to the bot for its Telegram group", tripId);
              });
    } catch (RuntimeException e) {
      log.warn(
          "Change of trip {} not sent to its Telegram group ({})",
          tripId,
          e.getClass().getSimpleName());
    }
  }
}
