package com.ruben.backend.user;

import com.ruben.backend.telegram.service.TelegramBot;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** An "enabled" bot for the tests: it keeps what is sent and never contacts Telegram. */
public class StubTelegramBot implements TelegramBot {

  public static final String USERNAME = "tripmate_test_bot";

  /** A message that the application asked the bot to send. */
  public record Sent(long chatId, String text) {}

  private final List<Sent> sent = new ArrayList<>();
  private int exportedLinks;

  @Override
  public void sendMessage(long chatId, String text) {
    sent.add(new Sent(chatId, text));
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
