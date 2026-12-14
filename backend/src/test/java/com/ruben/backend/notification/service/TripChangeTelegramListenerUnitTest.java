package com.ruben.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.ruben.backend.activity.entity.ActivityLogAction;
import com.ruben.backend.notification.config.MailProperties;
import com.ruben.backend.notification.event.ItineraryChangedEvent;
import com.ruben.backend.notification.event.ParticipantJoinedEvent;
import com.ruben.backend.notification.event.ParticipantLeftEvent;
import com.ruben.backend.notification.event.TripDatesChangedEvent;
import com.ruben.backend.telegram.client.TelegramApiException;
import com.ruben.backend.telegram.service.TelegramBot;
import com.ruben.backend.trip.service.TripTelegramService;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;

@Tag("A6")
@ExtendWith(MockitoExtension.class)
class TripChangeTelegramListenerUnitTest {

  private static final long CHAT_ID = -1001L;
  private static final LocalDate DAY = LocalDate.of(2027, 7, 10);
  private static final TripDatesChangedEvent DATES =
      new TripDatesChangedEvent(1L, "Ana", DAY, DAY, DAY, DAY.plusDays(1));
  private static final ItineraryChangedEvent ITINERARY =
      new ItineraryChangedEvent(1L, "Ana", ActivityLogAction.CREATED, "Secret plan", List.of());
  private static final ParticipantJoinedEvent JOINED = new ParticipantJoinedEvent(1L, 8L, "Bob");
  private static final ParticipantLeftEvent LEFT = new ParticipantLeftEvent(1L, "Bob", null);

  @Mock private TripTelegramService tripTelegramService;
  @Mock private TelegramBot telegramBot;

  private final TripChangeComposer composer =
      new TripChangeComposer(new MailProperties("from@example.com", "https://tripmate.example"));
  private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
  private final Logger logger = (Logger) LoggerFactory.getLogger(TripChangeTelegramListener.class);

  private TripChangeTelegramListener listener;

  @BeforeEach
  void setUp() {
    listener = new TripChangeTelegramListener(tripTelegramService, composer, telegramBot);
    logs.start();
    logger.addAppender(logs);
  }

  @AfterEach
  void stopCapturingLogs() {
    logger.detachAppender(logs);
  }

  private void handleEveryEvent() {
    listener.onTripDatesChanged(DATES);
    listener.onItineraryChanged(ITINERARY);
    listener.onParticipantJoined(JOINED);
    listener.onParticipantLeft(LEFT);
  }

  @Test
  void eachChangeIsSentToTheGroupOfTheTrip() {
    when(tripTelegramService.findGroupChatId(1L)).thenReturn(Optional.of(CHAT_ID));

    handleEveryEvent();

    verify(telegramBot).sendMessage(CHAT_ID, composer.compose(DATES));
    verify(telegramBot).sendMessage(CHAT_ID, composer.compose(ITINERARY));
    verify(telegramBot).sendMessage(CHAT_ID, composer.compose(JOINED));
    verify(telegramBot).sendMessage(CHAT_ID, composer.compose(LEFT));
  }

  @Test
  void aTripWithoutGroupSendsNothing() {
    when(tripTelegramService.findGroupChatId(1L)).thenReturn(Optional.empty());

    handleEveryEvent();

    verifyNoInteractions(telegramBot);
  }

  @Test
  void aFailedSendIsLoggedWithoutTheText() {
    when(tripTelegramService.findGroupChatId(1L)).thenReturn(Optional.of(CHAT_ID));
    String text = composer.compose(ITINERARY);
    doThrow(new TelegramApiException("sendMessage", 429, "Too many: " + text))
        .when(telegramBot)
        .sendMessage(CHAT_ID, text);

    assertThatCode(() -> listener.onItineraryChanged(ITINERARY)).doesNotThrowAnyException();

    assertThat(logs.list)
        .singleElement()
        .satisfies(
            line -> {
              assertThat(line.getFormattedMessage())
                  .contains("trip 1", "(TelegramApiException)")
                  .doesNotContain("Secret plan", "Ana");
              assertThat(line.getThrowableProxy()).isNull();
            });
  }
}
