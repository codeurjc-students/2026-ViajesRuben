package com.ruben.backend.telegram.polling;

import com.ruben.backend.telegram.client.TelegramApiException;
import com.ruben.backend.telegram.client.TelegramBotApiClient;
import com.ruben.backend.telegram.dto.Update;
import com.ruben.backend.telegram.service.TelegramUpdateHandler;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.util.StringUtils;

/**
 * Receives the updates of the bot by long polling, in one background thread that starts when the
 * application is ready and stops with it. Every update goes to every handler, and the offset moves
 * past it whatever the handlers do, so that no update is handled twice. Errors are retried with a
 * delay that doubles up to a maximum. It only exists when there is a token.
 */
public class TelegramPoller {

  private static final Logger log = LoggerFactory.getLogger(TelegramPoller.class);

  static final String THREAD_NAME = "telegram-poller";
  static final int POLL_TIMEOUT_SECONDS = 30;
  static final Duration INITIAL_DELAY = Duration.ofSeconds(1);
  static final Duration MAX_DELAY = Duration.ofSeconds(60);
  private static final Duration STOP_WAIT = Duration.ofSeconds(5);

  private final TelegramBotApiClient client;
  private final String configuredUsername;
  private final List<TelegramUpdateHandler> handlers;
  private final Sleeper sleeper;

  private volatile boolean running = true;
  private Thread thread;
  private long offset;

  public TelegramPoller(
      TelegramBotApiClient client,
      String configuredUsername,
      List<TelegramUpdateHandler> handlers,
      Sleeper sleeper) {
    this.client = client;
    this.configuredUsername = configuredUsername;
    this.handlers = List.copyOf(handlers);
    this.sleeper = sleeper;
  }

  @EventListener(ApplicationReadyEvent.class)
  public synchronized void start() {
    if (thread != null || !running) {
      return;
    }
    thread = new Thread(this::run, THREAD_NAME);
    thread.setDaemon(true);
    thread.start();
  }

  /** Interrupts the pending request, which would otherwise hold the shutdown for up to 30 s. */
  @PreDestroy
  public void stop() {
    Thread polling;
    synchronized (this) {
      running = false;
      polling = thread;
    }
    if (polling == null) {
      return;
    }
    polling.interrupt();
    try {
      polling.join(STOP_WAIT);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
    if (polling.isAlive()) {
      log.warn("The Telegram poller did not stop in {} s", STOP_WAIT.toSeconds());
    }
  }

  /** The body of the thread; package-private so that the tests can run it without a thread. */
  void run() {
    try {
      if (connect()) {
        poll();
      }
    } catch (RuntimeException e) {
      // Only the class: a message could hold text of a user.
      log.error("The Telegram poller stopped: {}", e.getClass().getSimpleName());
    }
  }

  /** Checks the token and removes the webhook; false if the poller must not go on. */
  private boolean connect() {
    Duration delay = INITIAL_DELAY;
    while (running) {
      try {
        String username = client.getMe().username();
        client.deleteWebhook();
        log.info("Telegram bot: enabled (@{})", username);
        warnIfUsernameDiffers(username);
        return true;
      } catch (TelegramApiException e) {
        if (e.isTokenRejected()) {
          log.error("Telegram bot: disabled (Telegram rejected TELEGRAM_BOT_TOKEN)");
          return false;
        }
        log.warn("{}; retrying in {} s", e.getMessage(), delay.toSeconds());
        if (!pause(delay)) {
          return false;
        }
        delay = grow(delay);
      }
    }
    return false;
  }

  /** A3 builds the t.me links from the configured username, so a wrong one breaks them. */
  private void warnIfUsernameDiffers(String actual) {
    if (!StringUtils.hasText(configuredUsername)) {
      return;
    }
    String configured = configuredUsername.strip();
    String withoutAt = configured.startsWith("@") ? configured.substring(1) : configured;
    if (!withoutAt.equalsIgnoreCase(actual)) {
      log.warn(
          "TELEGRAM_BOT_USERNAME is \"{}\" but Telegram says the bot is \"{}\"; "
              + "the t.me links will use the configured one",
          configured,
          actual);
    }
  }

  private void poll() {
    Duration delay = INITIAL_DELAY;
    while (running) {
      try {
        List<Update> updates = client.getUpdates(offset, POLL_TIMEOUT_SECONDS);
        delay = INITIAL_DELAY;
        dispatchAll(updates);
      } catch (TelegramApiException e) {
        if (!running) {
          return;
        }
        logPollFailure(e, delay);
        if (!pause(delay)) {
          return;
        }
        delay = grow(delay);
      } catch (RuntimeException e) {
        // A bug must not end the polling for good; only the class, as a message could hold text.
        log.warn(
            "Telegram getUpdates failed: {}; retrying in {} s",
            e.getClass().getSimpleName(),
            delay.toSeconds());
        if (!pause(delay)) {
          return;
        }
        delay = grow(delay);
      }
    }
  }

  private void logPollFailure(TelegramApiException e, Duration delay) {
    if (e.isConflict()) {
      log.warn(
          "Telegram getUpdates conflict: another instance is polling with the same token "
              + "(only one running instance per token); retrying in {} s",
          delay.toSeconds());
    } else {
      log.warn("{}; retrying in {} s", e.getMessage(), delay.toSeconds());
    }
  }

  private void dispatchAll(List<Update> updates) {
    for (Update update : updates) {
      dispatch(update);
      offset = update.updateId() + 1;
    }
  }

  private void dispatch(Update update) {
    for (TelegramUpdateHandler handler : handlers) {
      try {
        handler.handle(update);
      } catch (RuntimeException e) {
        // Only the class: a message could hold text of a user.
        log.warn(
            "Telegram update {} failed in {}: {}",
            update.updateId(),
            handler.getClass().getSimpleName(),
            e.getClass().getSimpleName());
      }
    }
  }

  /** Waits; false if the poller was stopped meanwhile. */
  private boolean pause(Duration delay) {
    try {
      sleeper.sleep(delay);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return false;
    }
    return running;
  }

  private static Duration grow(Duration delay) {
    Duration doubled = delay.multipliedBy(2);
    return doubled.compareTo(MAX_DELAY) > 0 ? MAX_DELAY : doubled;
  }
}
