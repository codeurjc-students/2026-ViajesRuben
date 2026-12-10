package com.ruben.backend.user.service;

import com.ruben.backend.telegram.dto.Message;
import com.ruben.backend.telegram.dto.Update;
import com.ruben.backend.telegram.service.TelegramBot;
import com.ruben.backend.telegram.service.TelegramUpdateHandler;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Handles what users write to the bot in private (A3): {@code /start <code>} connects their account
 * and anything else gets a short explanation. Groups and channels are ignored. It is not
 * transactional, so the reply is only sent once the connection is stored.
 */
@Component
public class TelegramStartHandler implements TelegramUpdateHandler {

  private static final String START = "/start";
  private static final String PRIVATE_CHAT = "private";

  private final TelegramLinkService linkService;
  private final TelegramReplies replies;
  private final TelegramBot telegramBot;

  public TelegramStartHandler(
      TelegramLinkService linkService, TelegramReplies replies, TelegramBot telegramBot) {
    this.linkService = linkService;
    this.replies = replies;
    this.telegramBot = telegramBot;
  }

  @Override
  public void handle(Update update) {
    Message message = update.message();
    if (message == null
        || message.from() == null
        || message.chat() == null
        || !PRIVATE_CHAT.equals(message.chat().type())) {
      return;
    }
    telegramBot.sendMessage(message.chat().id(), replyTo(message));
  }

  private String replyTo(Message message) {
    String[] words = message.text() == null ? new String[0] : message.text().strip().split("\\s+");
    if (words.length != 2 || !START.equals(words[0])) {
      return replies.help();
    }
    return replies.forResult(link(words[1], message.from().id()));
  }

  private LinkResult link(String code, long telegramUserId) {
    try {
      return linkService.link(code, telegramUserId);
    } catch (DataIntegrityViolationException e) {
      // Another request connected the same Telegram account between the check and the write.
      return LinkResult.ALREADY_LINKED;
    }
  }
}
