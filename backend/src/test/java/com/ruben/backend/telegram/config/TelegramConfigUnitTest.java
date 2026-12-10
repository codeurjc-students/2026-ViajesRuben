package com.ruben.backend.telegram.config;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.ruben.backend.telegram.client.TelegramBotApiClient;
import com.ruben.backend.telegram.polling.TelegramPoller;
import com.ruben.backend.telegram.service.DisabledTelegramBot;
import com.ruben.backend.telegram.service.TelegramBot;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

@Tag("A3")
@Tag("A4")
@Tag("A5")
@Tag("A6")
class TelegramConfigUnitTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withUserConfiguration(TelegramConfig.class, TelegramPropertiesRegistrar.class);

  private final Logger configLogger = (Logger) LoggerFactory.getLogger(TelegramConfig.class);
  private ListAppender<ILoggingEvent> appender;

  @BeforeEach
  void attachAppender() {
    appender = new ListAppender<>();
    appender.start();
    configLogger.addAppender(appender);
  }

  @AfterEach
  void detachAppender() {
    configLogger.detachAppender(appender);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "   "})
  void aBlankTokenDisablesTheBot(String token) {
    runner
        .withPropertyValues("app.telegram.bot-token=" + token)
        .run(
            context -> {
              assertThat(context).hasSingleBean(TelegramBot.class);
              assertThat(context.getBean(TelegramBot.class))
                  .isInstanceOf(DisabledTelegramBot.class);
              assertThat(context).doesNotHaveBean(TelegramBotApiClient.class);
              assertThat(context).doesNotHaveBean(TelegramPoller.class);
            });

    assertThat(appender.list)
        .extracting(ILoggingEvent::getFormattedMessage)
        .containsExactly("Telegram bot: disabled (TELEGRAM_BOT_TOKEN is empty)");
  }

  @Test
  void noTokenAtAllDisablesTheBot() {
    runner.run(
        context ->
            assertThat(context.getBean(TelegramBot.class)).isInstanceOf(DisabledTelegramBot.class));
  }

  @Test
  void aTokenEnablesTheBotClient() {
    runner
        .withPropertyValues(
            "app.telegram.bot-token=123:test-token\n", "app.telegram.bot-username=tripmate_bot")
        .run(
            context -> {
              assertThat(context).hasSingleBean(TelegramBotApiClient.class);
              assertThat(context).hasSingleBean(TelegramPoller.class);
              assertThat(context.getBean(TelegramBot.class))
                  .isInstanceOf(TelegramBotApiClient.class);
              assertThat(context.getBean(TelegramBot.class).username()).contains("tripmate_bot");
            });

    assertThat(appender.list).isEmpty();
  }

  /**
   * Registers the properties record like the application does with `@ConfigurationPropertiesScan`.
   */
  @EnableConfigurationProperties(TelegramProperties.class)
  static class TelegramPropertiesRegistrar {}
}
