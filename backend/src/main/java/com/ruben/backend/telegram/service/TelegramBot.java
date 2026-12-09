package com.ruben.backend.telegram.service;

/**
 * What the rest of the backend can ask of the Telegram bot. It does nothing when the bot is off.
 */
public interface TelegramBot {

  /**
   * Sends a text message to a chat.
   *
   * @throws com.ruben.backend.telegram.client.TelegramApiException if Telegram does not accept it
   */
  void sendMessage(long chatId, String text);
}
