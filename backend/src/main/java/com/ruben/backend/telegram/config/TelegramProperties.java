package com.ruben.backend.telegram.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Token and username of the Telegram bot (`app.telegram.*`). Without a token the bot is off. */
@ConfigurationProperties("app.telegram")
public record TelegramProperties(String botToken, String botUsername) {

  /** Leaves the token out, so that it cannot end up in a log. */
  @Override
  public String toString() {
    return "TelegramProperties[botUsername=" + botUsername + "]";
  }
}
