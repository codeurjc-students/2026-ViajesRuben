package com.ruben.backend.telegram.polling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.ruben.backend.telegram.client.TelegramApiException;
import com.ruben.backend.telegram.client.TelegramBotApiClient;
import com.ruben.backend.telegram.dto.TelegramUser;
import com.ruben.backend.telegram.dto.Update;
import com.ruben.backend.telegram.service.TelegramUpdateHandler;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InOrder;
import org.slf4j.LoggerFactory;

@Tag("A3")
@Tag("A4")
@Tag("A5")
@Tag("A6")
class TelegramPollerUnitTest {

  private static final TelegramUser BOT = new TelegramUser(9L, true, "TripMate", "tripmate_bot");

  private final TelegramBotApiClient client = mock(TelegramBotApiClient.class);
  private final TelegramUpdateHandler handler = mock(TelegramUpdateHandler.class);
  private final List<Duration> sleeps = new ArrayList<>();

  private final Logger pollerLogger = (Logger) LoggerFactory.getLogger(TelegramPoller.class);
  private ListAppender<ILoggingEvent> appender;

  private TelegramPoller poller;

  /** Stops the poller once this many waits were requested. */
  private int stopAfterSleeps = Integer.MAX_VALUE;

  @BeforeEach
  void setUp() {
    appender = new ListAppender<>();
    appender.start();
    pollerLogger.addAppender(appender);
    poller = newPoller("tripmate_bot", handler);
    when(client.getMe()).thenReturn(BOT);
  }

  @AfterEach
  void tearDown() {
    pollerLogger.detachAppender(appender);
    poller.stop();
  }

  private TelegramPoller newPoller(String username, TelegramUpdateHandler... handlers) {
    return new TelegramPoller(
        client,
        username,
        List.of(handlers),
        duration -> {
          sleeps.add(duration);
          if (sleeps.size() >= stopAfterSleeps) {
            poller.stop();
          }
        });
  }

  private static Update update(long id) {
    return new Update(id, null, null);
  }

  private static TelegramApiException failure(int status) {
    return new TelegramApiException("getUpdates", status, "failed");
  }

  private List<String> logs() {
    return appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
  }

  @Test
  void checksTheTokenRemovesTheWebhookAndLogsTheUsername() {
    when(client.getUpdates(anyLong(), anyInt()))
        .thenAnswer(
            invocation -> {
              poller.stop();
              return List.of();
            });

    poller.run();

    InOrder order = inOrder(client);
    order.verify(client).getMe();
    order.verify(client).deleteWebhook();
    order.verify(client).getUpdates(0, 30);
    assertThat(logs()).contains("Telegram bot: enabled (@tripmate_bot)");
  }

  @Test
  void theOffsetMovesPastEachUpdateSoNoneIsHandledTwice() {
    when(client.getUpdates(0, 30)).thenReturn(List.of(update(5), update(6)));
    when(client.getUpdates(7, 30))
        .thenAnswer(
            invocation -> {
              poller.stop();
              return List.of();
            });

    poller.run();

    verify(handler).handle(update(5));
    verify(handler).handle(update(6));
    verify(client).getUpdates(7, 30);
  }

  @Test
  void aFailingHandlerDoesNotStopTheLoopNorTheOtherHandlers() {
    TelegramUpdateHandler failing = mock(TelegramUpdateHandler.class);
    doThrow(new IllegalStateException("text of a user")).when(failing).handle(update(5));
    poller = newPoller("tripmate_bot", failing, handler);
    when(client.getUpdates(0, 30)).thenReturn(List.of(update(5), update(6)));
    when(client.getUpdates(7, 30))
        .thenAnswer(
            invocation -> {
              poller.stop();
              return List.of();
            });

    poller.run();

    verify(failing).handle(update(5));
    verify(failing).handle(update(6));
    verify(handler).handle(update(5));
    verify(handler).handle(update(6));
    verify(client).getUpdates(7, 30);
    assertThat(logs())
        .anySatisfy(
            message ->
                assertThat(message)
                    .contains("Telegram update 5 failed")
                    .contains("IllegalStateException")
                    .doesNotContain("text of a user"));
  }

  @Test
  void theRetryDelayGrowsAndIsCapped() {
    stopAfterSleeps = 9;
    when(client.getUpdates(anyLong(), anyInt())).thenThrow(failure(502));

    poller.run();

    assertThat(sleeps)
        .extracting(Duration::toSeconds)
        .containsExactly(1L, 2L, 4L, 8L, 16L, 32L, 60L, 60L, 60L);
  }

  @Test
  void theDelayStartsAgainAfterASuccessfulCall() {
    stopAfterSleeps = 3;
    when(client.getUpdates(anyLong(), anyInt()))
        .thenThrow(failure(502))
        .thenThrow(failure(0))
        .thenReturn(List.of())
        .thenThrow(failure(500));

    poller.run();

    assertThat(sleeps).extracting(Duration::toSeconds).containsExactly(1L, 2L, 1L);
  }

  @Test
  void aConflictIsLoggedAsAnotherInstanceAndRetried() {
    stopAfterSleeps = 1;
    when(client.getUpdates(anyLong(), anyInt())).thenThrow(failure(409));

    poller.run();

    assertThat(sleeps).hasSize(1);
    assertThat(logs())
        .anySatisfy(
            message ->
                assertThat(message)
                    .contains("another instance is polling with the same token")
                    .contains("only one running instance per token")
                    .contains("retrying in 1 s"));
    assertThat(appender.list)
        .filteredOn(event -> event.getFormattedMessage().contains("another instance"))
        .allSatisfy(event -> assertThat(event.getLevel().toString()).isEqualTo("WARN"));
  }

  @Test
  void anUnexpectedErrorOfTheClientIsRetriedToo() {
    stopAfterSleeps = 1;
    when(client.getUpdates(anyLong(), anyInt())).thenThrow(new IllegalStateException("boom"));

    poller.run();

    assertThat(sleeps).hasSize(1);
    assertThat(logs()).anyMatch(message -> message.contains("IllegalStateException"));
  }

  @Test
  void aRejectedTokenLogsAnErrorAndNeverPolls() {
    when(client.getMe()).thenThrow(new TelegramApiException("getMe", 401, "Unauthorized"));

    poller.run();

    verify(client, never()).deleteWebhook();
    verify(client, never()).getUpdates(anyLong(), anyInt());
    assertThat(logs()).contains("Telegram bot: disabled (Telegram rejected TELEGRAM_BOT_TOKEN)");
    assertThat(appender.list).anyMatch(event -> event.getLevel().toString().equals("ERROR"));
    assertThat(sleeps).isEmpty();
  }

  @Test
  void aNetworkErrorAtStartIsRetriedWithADelay() {
    when(client.getMe())
        .thenThrow(new TelegramApiException("getMe", 0, "ResourceAccessException"))
        .thenReturn(BOT);
    when(client.getUpdates(anyLong(), anyInt()))
        .thenAnswer(
            invocation -> {
              poller.stop();
              return List.of();
            });

    poller.run();

    assertThat(sleeps).extracting(Duration::toSeconds).containsExactly(1L);
    assertThat(logs()).contains("Telegram bot: enabled (@tripmate_bot)");
  }

  @ParameterizedTest
  @CsvSource(
      value = {
        "tripmate_bot,false",
        "@TripMate_Bot,false",
        "' @tripmate_bot ',false",
        "'',false",
        "other_bot,true"
      })
  void warnsWhenTheConfiguredUsernameDiffersFromTheOneOfTelegram(String configured, boolean warns) {
    poller = newPoller(configured, handler);
    when(client.getUpdates(anyLong(), anyInt()))
        .thenAnswer(
            invocation -> {
              poller.stop();
              return List.of();
            });

    poller.run();

    List<String> warnings =
        appender.list.stream()
            .filter(event -> event.getLevel().toString().equals("WARN"))
            .map(ILoggingEvent::getFormattedMessage)
            .toList();
    if (warns) {
      assertThat(warnings)
          .singleElement()
          .satisfies(
              message ->
                  assertThat(message).contains("\"other_bot\"").contains("\"tripmate_bot\""));
    } else {
      assertThat(warnings).isEmpty();
    }
  }

  @Test
  void theThreadStartsWithStartAndEndsWithStop() throws InterruptedException {
    CountDownLatch polling = new CountDownLatch(1);
    when(client.getUpdates(anyLong(), anyInt()))
        .thenAnswer(
            invocation -> {
              polling.countDown();
              try {
                new CountDownLatch(1).await();
              } catch (InterruptedException e) {
                throw new TelegramApiException("getUpdates", 0, "interrupted");
              }
              return List.of();
            });

    poller.start();
    assertThat(polling.await(5, TimeUnit.SECONDS)).isTrue();
    Thread thread = findThread();
    assertThat(thread).isNotNull();
    assertThat(thread.isDaemon()).isTrue();

    poller.stop();

    assertThat(thread.isAlive()).isFalse();
  }

  @Test
  void stoppingAPollerThatNeverStartedDoesNothing() {
    poller.stop();
    poller.start();

    assertThat(findThread()).isNull();
  }

  private static Thread findThread() {
    return Thread.getAllStackTraces().keySet().stream()
        .filter(thread -> thread.getName().equals("telegram-poller"))
        .findFirst()
        .orElse(null);
  }
}
