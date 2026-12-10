package com.ruben.backend.common.error;

/** The Telegram bot is off or cannot be reached; answered with 503. */
public class TelegramUnavailableException extends RuntimeException {

  public TelegramUnavailableException(String message) {
    super(message);
  }
}
