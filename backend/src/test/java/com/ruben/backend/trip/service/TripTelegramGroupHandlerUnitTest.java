package com.ruben.backend.trip.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ruben.backend.telegram.client.TelegramApiException;
import com.ruben.backend.telegram.dto.Chat;
import com.ruben.backend.telegram.dto.ChatMember;
import com.ruben.backend.telegram.dto.ChatMemberUpdated;
import com.ruben.backend.telegram.dto.Message;
import com.ruben.backend.telegram.dto.TelegramUser;
import com.ruben.backend.telegram.dto.Update;
import com.ruben.backend.telegram.service.TelegramBot;
import com.ruben.backend.trip.service.GroupLinkResult.Outcome;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@Tag("A4")
@ExtendWith(MockitoExtension.class)
class TripTelegramGroupHandlerUnitTest {

  private static final long CHAT_ID = -100L;
  private static final long NEW_CHAT_ID = -1_000_000_000_100L;
  private static final TelegramUser ANA = new TelegramUser(555L, false, "Ana", null);
  private static final String LINK = "https://t.me/+abc";

  @Mock private TripTelegramService telegramService;
  @Mock private TelegramBot telegramBot;

  private final TripTelegramReplies replies = new TripTelegramReplies();
  private TripTelegramGroupHandler handler;

  @BeforeEach
  void setUp() {
    handler = new TripTelegramGroupHandler(telegramService, replies, telegramBot);
  }

  private static Update message(String chatType, TelegramUser from, String text) {
    Chat chat = new Chat(CHAT_ID, chatType, "Rome");
    return new Update(1, new Message(2, chat, from, text, null), null);
  }

  private static Update start(String text) {
    return message("group", ANA, text);
  }

  private static Update migration() {
    Chat chat = new Chat(CHAT_ID, "group", "Rome");
    return new Update(1, new Message(2, chat, null, null, NEW_CHAT_ID), null);
  }

  private static Update membership(String chatType, String status) {
    Chat chat = new Chat(CHAT_ID, chatType, "Rome");
    return new Update(1, null, new ChatMemberUpdated(chat, ANA, new ChatMember(status, null)));
  }

  private void botUsername() {
    when(telegramBot.username()).thenReturn(Optional.of("tripmate_bot"));
  }

  private void linkReturns(Outcome outcome) {
    String name = outcome == Outcome.LINKED ? "Rome" : null;
    when(telegramService.linkGroup("a-code", 555L, CHAT_ID))
        .thenReturn(new GroupLinkResult(outcome, null, name));
  }

  private static TelegramApiException noRights() {
    return new TelegramApiException("exportChatInviteLink", 400, "not enough rights");
  }

  @ParameterizedTest
  @ValueSource(strings = {"group", "supergroup"})
  void startWithACodeLinksTheGroupThenCreatesTheLinkAndWelcomesIt(String chatType) {
    botUsername();
    linkReturns(Outcome.LINKED);
    when(telegramService.needsInviteLink(CHAT_ID)).thenReturn(true);
    when(telegramBot.exportChatInviteLink(CHAT_ID)).thenReturn(LINK);

    handler.handle(message(chatType, ANA, "/start@tripmate_bot a-code"));

    InOrder order = inOrder(telegramService, telegramBot);
    order.verify(telegramService).linkGroup("a-code", 555L, CHAT_ID);
    order.verify(telegramBot).exportChatInviteLink(CHAT_ID);
    order.verify(telegramService).storeInviteLink(CHAT_ID, LINK, true);
    order.verify(telegramBot).sendMessage(CHAT_ID, replies.linked("Rome"));
  }

  @Test
  void aBotThatIsNotAnAdministratorYetAsksToBeOne() {
    linkReturns(Outcome.LINKED);
    when(telegramService.needsInviteLink(CHAT_ID)).thenReturn(true);
    when(telegramBot.exportChatInviteLink(CHAT_ID)).thenThrow(noRights());

    handler.handle(start("/start a-code"));

    verify(telegramService, never()).storeInviteLink(anyLong(), anyString(), anyBoolean());
    verify(telegramBot).sendMessage(CHAT_ID, replies.linkedWithoutRights("Rome"));
  }

  @ParameterizedTest
  @EnumSource(value = Outcome.class, mode = EnumSource.Mode.EXCLUDE, names = "LINKED")
  void aGroupThatIsNotLinkedIsToldWhy(Outcome outcome) {
    linkReturns(outcome);

    handler.handle(start("/start a-code"));

    verify(telegramBot).sendMessage(CHAT_ID, replies.failure(outcome));
    verify(telegramBot, never()).exportChatInviteLink(anyLong());
  }

  @Test
  void aChatLinkedAtTheSameTimeByAnotherRequestIsInUse() {
    when(telegramService.linkGroup("a-code", 555L, CHAT_ID))
        .thenThrow(new DataIntegrityViolationException("duplicate"));

    handler.handle(start("/start a-code"));

    verify(telegramBot).sendMessage(CHAT_ID, replies.failure(Outcome.GROUP_IN_USE));
  }

  @Test
  void aReplyThatTelegramRejectsDoesNotFail() {
    linkReturns(Outcome.INVALID);
    doThrow(new TelegramApiException("sendMessage", 403, "kicked"))
        .when(telegramBot)
        .sendMessage(anyLong(), anyString());

    assertThatCode(() -> handler.handle(start("/start a-code"))).doesNotThrowAnyException();
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"hello", "/start", "/start a-code more", "/help a-code"})
  void otherTextsInAGroupAreIgnored(String text) {
    handler.handle(start(text));

    verifyNoInteractions(telegramService);
  }

  @Test
  void aCommandForAnotherBotIsIgnored() {
    botUsername();

    handler.handle(start("/start@other_bot a-code"));

    verifyNoInteractions(telegramService);
  }

  @Test
  void aMessageWithoutSenderCannotLink() {
    handler.handle(message("group", null, "/start a-code"));

    verifyNoInteractions(telegramService);
  }

  @Test
  void privateChatsAndChannelsAreNotForThisHandler() {
    handler.handle(message("private", ANA, "/start a-code"));
    handler.handle(message("channel", ANA, "/start a-code"));
    handler.handle(membership("private", "kicked"));
    handler.handle(new Update(1, new Message(2, null, ANA, "/start a-code", null), null));
    handler.handle(new Update(1, null, null));

    verifyNoInteractions(telegramService, telegramBot);
  }

  @Test
  void promotionToAdministratorCreatesTheMissingLinkWithoutAMessage() {
    when(telegramService.needsInviteLink(CHAT_ID)).thenReturn(true);
    when(telegramBot.exportChatInviteLink(CHAT_ID)).thenReturn(LINK);

    handler.handle(membership("supergroup", "administrator"));

    verify(telegramService).storeInviteLink(CHAT_ID, LINK, true);
    verify(telegramBot, never()).sendMessage(anyLong(), anyString());
  }

  @Test
  void aStoredLinkIsNeverReplaced() {
    when(telegramService.needsInviteLink(CHAT_ID)).thenReturn(false);

    handler.handle(membership("supergroup", "administrator"));

    verify(telegramBot, never()).exportChatInviteLink(anyLong());
  }

  @Test
  void aMigrationMovesTheGroupThenCreatesTheLinkOfTheSupergroup() {
    when(telegramService.needsInviteLink(NEW_CHAT_ID)).thenReturn(true);
    when(telegramBot.exportChatInviteLink(NEW_CHAT_ID)).thenReturn(LINK);

    handler.handle(migration());

    InOrder order = inOrder(telegramService, telegramBot);
    order.verify(telegramService).migrateGroup(CHAT_ID, NEW_CHAT_ID);
    order.verify(telegramBot).exportChatInviteLink(NEW_CHAT_ID);
    order.verify(telegramService).storeInviteLink(NEW_CHAT_ID, LINK, false);
  }

  @Test
  void aMigrationWithoutAdministratorRightsLeavesTheLinkForThePromotion() {
    when(telegramService.needsInviteLink(NEW_CHAT_ID)).thenReturn(true);
    when(telegramBot.exportChatInviteLink(NEW_CHAT_ID)).thenThrow(noRights());

    handler.handle(migration());

    verify(telegramService, never()).storeInviteLink(anyLong(), anyString(), anyBoolean());
    verify(telegramBot, never()).sendMessage(anyLong(), anyString());
  }

  @ParameterizedTest
  @ValueSource(strings = {"left", "kicked"})
  void removingTheBotUnlinksTheGroup(String status) {
    handler.handle(membership("group", status));

    verify(telegramService).unlinkGroup(CHAT_ID);
  }

  @Test
  void beingAddedAsAMemberChangesNothing() {
    handler.handle(membership("group", "member"));

    verifyNoInteractions(telegramService);
  }
}
