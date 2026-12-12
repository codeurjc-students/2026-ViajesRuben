package com.ruben.backend.user;

import com.ruben.backend.telegram.service.TelegramBot;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** An "enabled" bot for the tests: it keeps what is sent and never contacts Telegram. */
public class StubTelegramBot implements TelegramBot {

  public static final String USERNAME = "tripmate_test_bot";

  /** A message that the application asked the bot to send. */
  public record Sent(long chatId, String text) {}

  /** Thread safe: the private messages (A5) are sent from the background. */
  private final List<Sent> sent = new CopyOnWriteArrayList<>();

  private int exportedLinks;

  @Override
  public synchronized void sendMessage(long chatId, String text) {
    sent.add(new Sent(chatId, text));
    notifyAll();
  }

  /** A different link every time, like Telegram. */
  @Override
  public String exportChatInviteLink(long chatId) {
    exportedLinks++;
    return "https://t.me/+invite" + exportedLinks;
  }

  @Override
  public Optional<String> username() {
    return Optional.of(USERNAME);
  }

  public List<Sent> sent() {
    return sent;
  }

  /**
   * Waits for messages sent in the background.
   *
   * @return whether at least {@code count} had been sent before the time ran out
   */
  public synchronized boolean waitForMessages(int count, long timeoutMillis)
      throws InterruptedException {
    long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
    while (sent.size() < count) {
      long remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
      if (remaining <= 0) {
        return false;
      }
      wait(remaining);
    }
    return true;
  }

  /** Puts the stub in place of the disabled bot of the tests. */
  @TestConfiguration(proxyBeanMethods = false)
  public static class Config {

    @Bean
    @Primary
    StubTelegramBot stubTelegramBot() {
      return new StubTelegramBot();
    }
  }
}
