package com.ruben.backend.telegram.service;

import java.util.Optional;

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

  /**
   * Creates the primary invite link of a group. It <strong>revokes the previous primary
   * link</strong> of the group, so call it only when there is no stored link to keep.
   *
   * @throws com.ruben.backend.telegram.client.TelegramApiException if Telegram does not accept it,
   *     for example because the bot is not an administrator allowed to invite users
   */
  String exportChatInviteLink(long chatId);

  /**
   * The username of the bot, without `@`, for its `t.me` links; empty when the bot is off or its
   * name cannot be known.
   */
  Optional<String> username();
}
