package com.ruben.backend.user.service;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ruben.backend.telegram.dto.Chat;
import com.ruben.backend.telegram.dto.Message;
import com.ruben.backend.telegram.dto.TelegramUser;
import com.ruben.backend.telegram.dto.Update;
import com.ruben.backend.telegram.service.TelegramBot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@Tag("A3")
@ExtendWith(MockitoExtension.class)
class TelegramStartHandlerUnitTest {

  private static final long CHAT_ID = 555L;
  private static final TelegramUser ANA = new TelegramUser(CHAT_ID, false, "Ana", "ana");

  @Mock private TelegramLinkService linkService;
  @Mock private TelegramBot telegramBot;

  private final TelegramReplies replies = new TelegramReplies();
  private TelegramStartHandler handler;

  @BeforeEach
  void setUp() {
    handler = new TelegramStartHandler(linkService, replies, telegramBot);
  }

  private static Update update(String chatType, TelegramUser from, String text) {
    return new Update(1, new Message(2, new Chat(CHAT_ID, chatType, null), from, text, null), null);
  }

  @ParameterizedTest
  @EnumSource(LinkResult.class)
  void theReplyToACodeIsSentAfterLinking(LinkResult result) {
    when(linkService.link("a-code", CHAT_ID)).thenReturn(result);

    handler.handle(update("private", ANA, "/start a-code"));

    InOrder order = inOrder(linkService, telegramBot);
    order.verify(linkService).link("a-code", CHAT_ID);
    order.verify(telegramBot).sendMessage(CHAT_ID, replies.forResult(result));
  }

  @Test
  void aTelegramAccountTakenAtTheSameTimeIsReportedAsAlreadyLinked() {
    when(linkService.link("a-code", CHAT_ID))
        .thenThrow(new DataIntegrityViolationException("duplicate"));

    handler.handle(update("private", ANA, "/start a-code"));

    verify(telegramBot).sendMessage(CHAT_ID, replies.forResult(LinkResult.ALREADY_LINKED));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"/start", "/start  ", "hello", "/help a-code", "/start two words"})
  void anyOtherMessageExplainsHowToConnect(String text) {
    handler.handle(update("private", ANA, text));

    verify(telegramBot).sendMessage(CHAT_ID, replies.help());
    verifyNoInteractions(linkService);
  }

  @ParameterizedTest
  @ValueSource(strings = {"group", "supergroup", "channel"})
  void chatsThatAreNotPrivateAreIgnored(String chatType) {
    handler.handle(update(chatType, ANA, "/start a-code"));

    verifyNoInteractions(linkService, telegramBot);
  }

  @Test
  void updatesWithoutMessageOrSenderAreIgnored() {
    handler.handle(new Update(1, null, null));
    handler.handle(update("private", null, "/start a-code"));
    handler.handle(new Update(1, new Message(2, null, ANA, "/start a-code", null), null));

    verifyNoInteractions(linkService, telegramBot);
  }
}
