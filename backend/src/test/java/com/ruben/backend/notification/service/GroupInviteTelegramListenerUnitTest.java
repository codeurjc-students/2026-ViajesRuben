package com.ruben.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.ruben.backend.notification.config.MailProperties;
import com.ruben.backend.notification.event.GroupInviteLinkStoredEvent;
import com.ruben.backend.notification.event.ParticipantJoinedEvent;
import com.ruben.backend.participation.dto.TelegramRecipient;
import com.ruben.backend.participation.service.ParticipationService;
import com.ruben.backend.telegram.client.TelegramApiException;
import com.ruben.backend.telegram.service.TelegramBot;
import com.ruben.backend.trip.dto.GroupInvite;
import com.ruben.backend.trip.service.TripTelegramService;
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

@Tag("A5")
@ExtendWith(MockitoExtension.class)
class GroupInviteTelegramListenerUnitTest {

  private static final String LINK = "https://t.me/+secretLink";
  private static final GroupInvite INVITE = new GroupInvite("Rome", LINK);
  private static final TelegramRecipient BOB = new TelegramRecipient(8L, 800L);
  private static final TelegramRecipient CARLOS = new TelegramRecipient(9L, 900L);
  private static final TelegramRecipient DANA = new TelegramRecipient(10L, 1000L);

  @Mock private TripTelegramService tripTelegramService;
  @Mock private ParticipationService participationService;
  @Mock private TelegramBot telegramBot;

  private final GroupInviteComposer composer =
      new GroupInviteComposer(new MailProperties("from@example.com", "https://tripmate.example"));
  private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
  private final Logger logger = (Logger) LoggerFactory.getLogger(GroupInviteTelegramListener.class);

  private GroupInviteTelegramListener listener;

  @BeforeEach
  void setUp() {
    listener =
        new GroupInviteTelegramListener(
            tripTelegramService, participationService, composer, telegramBot);
    logs.start();
    logger.addAppender(logs);
  }

  @AfterEach
  void stopCapturingLogs() {
    logger.detachAppender(logs);
  }

  private void tripHasGroup() {
    when(tripTelegramService.findGroupInvite(1L)).thenReturn(Optional.of(INVITE));
  }

  private String loggedText() {
    return logs.list.stream().map(ILoggingEvent::getFormattedMessage).reduce("", String::concat);
  }

  @Test
  void aStoredLinkIsSentToEveryRecipient() {
    tripHasGroup();
    when(participationService.findTelegramRecipients(1L)).thenReturn(List.of(BOB, CARLOS));

    listener.onGroupInviteLinkStored(new GroupInviteLinkStoredEvent(1L));

    String text = composer.compose(1L, INVITE);
    verify(telegramBot).sendMessage(800L, text);
    verify(telegramBot).sendMessage(900L, text);
  }

  @Test
  void aFailedSendDoesNotStopTheOthersAndIsLoggedWithoutLinkOrText() {
    tripHasGroup();
    when(participationService.findTelegramRecipients(1L)).thenReturn(List.of(BOB, CARLOS, DANA));
    String text = composer.compose(1L, INVITE);
    doThrow(new TelegramApiException("sendMessage", 403, "blocked " + LINK))
        .when(telegramBot)
        .sendMessage(800L, text);
    doThrow(new IllegalStateException(LINK)).when(telegramBot).sendMessage(900L, text);

    assertThatCode(() -> listener.onGroupInviteLinkStored(new GroupInviteLinkStoredEvent(1L)))
        .doesNotThrowAnyException();

    verify(telegramBot).sendMessage(1000L, text);
    assertThat(loggedText())
        .contains(
            "trip 1 to user 8 not sent (TelegramApiException)",
            "trip 1 to user 9 not sent (IllegalStateException)")
        .doesNotContain(LINK, "Rome");
    assertThat(logs.list).allMatch(line -> line.getThrowableProxy() == null);
  }

  @Test
  void aTripWithoutInviteLinkSendsNothing() {
    when(tripTelegramService.findGroupInvite(1L)).thenReturn(Optional.empty());

    listener.onGroupInviteLinkStored(new GroupInviteLinkStoredEvent(1L));
    listener.onParticipantJoined(new ParticipantJoinedEvent(1L, 8L, "Bob"));

    verifyNoInteractions(participationService, telegramBot);
  }

  @Test
  void aNewParticipantGetsTheLinkAndOnlyThem() {
    tripHasGroup();
    when(participationService.findTelegramRecipient(1L, 8L)).thenReturn(Optional.of(BOB));

    listener.onParticipantJoined(new ParticipantJoinedEvent(1L, 8L, "Bob"));

    verify(telegramBot).sendMessage(800L, composer.compose(1L, INVITE));
    verify(participationService, never()).findTelegramRecipients(anyLong());
  }

  @Test
  void aNewParticipantTheBotCannotWriteToGetsNothing() {
    tripHasGroup();
    when(participationService.findTelegramRecipient(1L, 8L)).thenReturn(Optional.empty());

    listener.onParticipantJoined(new ParticipantJoinedEvent(1L, 8L, "Bob"));

    verify(telegramBot, never()).sendMessage(anyLong(), anyString());
  }
}
