package com.ruben.backend.trip.service;

import com.ruben.backend.telegram.client.TelegramApiException;
import com.ruben.backend.telegram.dto.Chat;
import com.ruben.backend.telegram.dto.ChatMemberUpdated;
import com.ruben.backend.telegram.dto.Message;
import com.ruben.backend.telegram.dto.Update;
import com.ruben.backend.telegram.service.TelegramBot;
import com.ruben.backend.telegram.service.TelegramUpdateHandler;
import com.ruben.backend.trip.service.GroupLinkResult.Outcome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Handles what happens to the bot in groups (A4): {@code /start <code>} links the group to a trip,
 * and the bot follows the group when it is promoted, becomes a supergroup or removes the bot.
 * Private chats are not for this handler. It is not transactional, so Telegram is only called once
 * the change is stored.
 *
 * <p>Creating an invite link revokes the previous primary link of the group, so it is only done
 * while the trip has no stored link.
 */
@Component
public class TripTelegramGroupHandler implements TelegramUpdateHandler {

  private static final Logger log = LoggerFactory.getLogger(TripTelegramGroupHandler.class);

  private static final String START = "/start";

  private final TripTelegramService telegramService;
  private final TripTelegramReplies replies;
  private final TelegramBot telegramBot;

  public TripTelegramGroupHandler(
      TripTelegramService telegramService, TripTelegramReplies replies, TelegramBot telegramBot) {
    this.telegramService = telegramService;
    this.replies = replies;
    this.telegramBot = telegramBot;
  }

  @Override
  public void handle(Update update) {
    if (update.message() != null) {
      handleMessage(update.message());
    }
    if (update.myChatMember() != null) {
      handleMembership(update.myChatMember());
    }
  }

  private void handleMessage(Message message) {
    if (!isGroup(message.chat())) {
      return;
    }
    long chatId = message.chat().id();
    if (message.migrateToChatId() != null) {
      long newChatId = message.migrateToChatId();
      telegramService.migrateGroup(chatId, newChatId);
      createMissingInviteLink(newChatId, false);
      return;
    }
    String code = startCode(message.text());
    if (code != null && message.from() != null) {
      link(code, message.from().id(), chatId);
    }
  }

  private void handleMembership(ChatMemberUpdated membership) {
    if (!isGroup(membership.chat()) || membership.newChatMember() == null) {
      return;
    }
    long chatId = membership.chat().id();
    String status = membership.newChatMember().status();
    if ("left".equals(status) || "kicked".equals(status)) {
      telegramService.unlinkGroup(chatId);
    } else if ("administrator".equals(status)) {
      createMissingInviteLink(chatId, true);
    }
  }

  private static boolean isGroup(Chat chat) {
    return chat != null && ("group".equals(chat.type()) || "supergroup".equals(chat.type()));
  }

  /** The code of {@code /start <code>} written to this bot; null for any other text. */
  private String startCode(String text) {
    if (text == null) {
      return null;
    }
    String[] words = text.strip().split("\\s+");
    return words.length == 2 && isStartForThisBot(words[0]) ? words[1] : null;
  }

  /** In a group Telegram writes {@code /start@bot}; a command for another bot is not ours. */
  private boolean isStartForThisBot(String command) {
    if (START.equals(command)) {
      return true;
    }
    return telegramBot
        .username()
        .map(username -> (START + "@" + username).equalsIgnoreCase(command))
        .orElse(false);
  }

  private void link(String code, long telegramUserId, long chatId) {
    GroupLinkResult result;
    try {
      result = telegramService.linkGroup(code, telegramUserId, chatId);
    } catch (DataIntegrityViolationException e) {
      // Another request linked the same chat between the check and the write.
      result = GroupLinkResult.failed(Outcome.GROUP_IN_USE);
    }
    if (result.outcome() != Outcome.LINKED) {
      reply(chatId, replies.failure(result.outcome()));
    } else if (createMissingInviteLink(chatId, true)) {
      reply(chatId, replies.linked(result.tripName()));
    } else {
      reply(chatId, replies.linkedWithoutRights(result.tripName()));
    }
  }

  /**
   * @param notifyParticipants whether the participants get the new link (A5)
   * @return false if the group needs a link and Telegram did not give it, which is what happens
   *     while the bot is not an administrator
   */
  private boolean createMissingInviteLink(long chatId, boolean notifyParticipants) {
    if (!telegramService.needsInviteLink(chatId)) {
      return true;
    }
    try {
      // This call revokes the previous primary link: only reached when none is stored.
      telegramService.storeInviteLink(
          chatId, telegramBot.exportChatInviteLink(chatId), notifyParticipants);
      return true;
    } catch (TelegramApiException e) {
      log.info("The invite link of a group could not be created yet: {}", e.getMessage());
      return false;
    }
  }

  private void reply(long chatId, String text) {
    try {
      telegramBot.sendMessage(chatId, text);
    } catch (TelegramApiException e) {
      log.warn("{}", e.getMessage());
    }
  }
}
