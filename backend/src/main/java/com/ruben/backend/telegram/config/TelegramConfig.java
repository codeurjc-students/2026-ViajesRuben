package com.ruben.backend.telegram.config;

import com.ruben.backend.telegram.client.TelegramBotApiClient;
import com.ruben.backend.telegram.polling.TelegramPoller;
import com.ruben.backend.telegram.service.DisabledTelegramBot;
import com.ruben.backend.telegram.service.TelegramBot;
import com.ruben.backend.telegram.service.TelegramUpdateHandler;
import java.net.http.HttpClient;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Turns the bot on with a token and leaves it off, with no network call, without one. */
@Configuration
public class TelegramConfig {

  private static final Logger log = LoggerFactory.getLogger(TelegramConfig.class);

  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
  // Longer than the 30 seconds that getUpdates is held open by Telegram.
  private static final Duration READ_TIMEOUT = Duration.ofSeconds(40);

  @Bean
  @Conditional(TelegramTokenCondition.class)
  TelegramBotApiClient telegramBotApiClient(TelegramProperties properties) {
    JdkClientHttpRequestFactory requestFactory =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
    requestFactory.setReadTimeout(READ_TIMEOUT);
    // Stripped because a trailing line break in a secret would make an invalid URL.
    return new TelegramBotApiClient(
        RestClient.builder().requestFactory(requestFactory),
        properties.botToken().strip(),
        properties.botUsername());
  }

  @Bean
  @Conditional(TelegramTokenCondition.class)
  TelegramPoller telegramPoller(
      TelegramBotApiClient client,
      TelegramProperties properties,
      ObjectProvider<TelegramUpdateHandler> handlers) {
    return new TelegramPoller(
        client, properties.botUsername(), handlers.orderedStream().toList(), Thread::sleep);
  }

  @Bean
  @Conditional(TelegramTokenCondition.Absent.class)
  TelegramBot disabledTelegramBot() {
    log.info("Telegram bot: disabled (TELEGRAM_BOT_TOKEN is empty)");
    return new DisabledTelegramBot();
  }
}
