package com.ruben.backend.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.telegram.client.TelegramBotApiClient;
import com.ruben.backend.telegram.polling.TelegramPoller;
import com.ruben.backend.telegram.service.DisabledTelegramBot;
import com.ruben.backend.telegram.service.TelegramBot;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;

@Tag("A3")
@Tag("A4")
@Tag("A5")
@Tag("A6")
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class TelegramBotIntegrationTest {

  @Autowired private ApplicationContext context;
  @Autowired private TelegramBot telegramBot;

  @Test
  void theApplicationStartsWithAnEmptyTokenAndTheBotIsOff() {
    assertThat(telegramBot).isInstanceOf(DisabledTelegramBot.class);
    assertThat(context.getBeanNamesForType(TelegramBotApiClient.class)).isEmpty();
    assertThat(context.getBeanNamesForType(TelegramPoller.class)).isEmpty();
  }

  @Test
  void noPollingThreadExists() {
    assertThat(Thread.getAllStackTraces().keySet())
        .noneMatch(thread -> thread.getName().equals("telegram-poller"));
  }

  @Test
  void sendingThroughTheDisabledBotDoesNothing() {
    telegramBot.sendMessage(1L, "Hello");
  }
}
