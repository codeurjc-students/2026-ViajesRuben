package com.ruben.backend.telegram.service;

import com.ruben.backend.telegram.client.TelegramApiException;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The bot when there is no token: nothing is sent and no network call is made. */
public class DisabledTelegramBot implements TelegramBot {

  private static final Logger log = LoggerFactory.getLogger(DisabledTelegramBot.class);

  @Override
  public void sendMessage(long chatId, String text) {
    log.debug("Telegram bot is disabled: message to chat {} not sent", chatId);
  }

  /** Never reached: without a token there are no updates that would ask for a link. */
  @Override
  public String exportChatInviteLink(long chatId) {
    throw new TelegramApiException("exportChatInviteLink", 0, "the bot is disabled");
  }

  @Override
  public Optional<String> username() {
    return Optional.empty();
  }
}
