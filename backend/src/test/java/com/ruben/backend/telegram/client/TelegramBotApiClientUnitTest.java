package com.ruben.backend.telegram.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.ruben.backend.telegram.dto.Update;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

@Tag("A3")
@Tag("A4")
@Tag("A5")
@Tag("A6")
class TelegramBotApiClientUnitTest {

  private static final String TOKEN = "123:test-token";
  private static final String BASE = "https://api.telegram.org/bot123:test-token/";

  private static final String UPDATES =
      """
      {"ok": true, "result": [
        {"update_id": 10, "message": {"message_id": 5, "date": 1,
           "chat": {"id": 77, "type": "private", "first_name": "Ana"},
           "from": {"id": 77, "is_bot": false, "first_name": "Ana", "username": "ana"},
           "text": "/start abc"}},
        {"update_id": 11, "my_chat_member": {"date": 2,
           "chat": {"id": -100, "type": "supergroup", "title": "Rome trip"},
           "from": {"id": 77, "is_bot": false, "first_name": "Ana"},
           "old_chat_member": {"status": "left", "user": {"id": 9, "is_bot": true, "first_name": "Bot"}},
           "new_chat_member": {"status": "administrator", "user": {"id": 9, "is_bot": true, "first_name": "Bot"}}}}
      ]}
      """;

  private MockRestServiceServer server;
  private TelegramBotApiClient client;

  private final Logger rootLogger = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
  private ListAppender<ILoggingEvent> appender;
  private Level previousLevel;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
    client = new TelegramBotApiClient(builder, TOKEN, "");

    appender = new ListAppender<>();
    appender.start();
    previousLevel = rootLogger.getLevel();
    rootLogger.setLevel(Level.DEBUG);
    rootLogger.addAppender(appender);
  }

  @AfterEach
  void tearDown() {
    rootLogger.detachAppender(appender);
    rootLogger.setLevel(previousLevel);
  }

  @Test
  void getMeReturnsTheBot() {
    server
        .expect(requestTo(BASE + "getMe"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withSuccess(
                """
                {"ok": true, "result": {"id": 9, "is_bot": true, "first_name": "TripMate",
                 "username": "tripmate_bot", "can_join_groups": true}}
                """,
                MediaType.APPLICATION_JSON));

    var bot = client.getMe();

    assertThat(bot.id()).isEqualTo(9L);
    assertThat(bot.isBot()).isTrue();
    assertThat(bot.username()).isEqualTo("tripmate_bot");
    server.verify();
  }

  @Test
  void theConfiguredUsernameIsUsedWithoutAskingTelegram() {
    TelegramBotApiClient configured =
        new TelegramBotApiClient(RestClient.builder(), TOKEN, " @tripmate_bot ");

    assertThat(configured.username()).contains("tripmate_bot");
  }

  @Test
  void withoutAConfiguredUsernameTelegramIsAskedOnce() {
    server
        .expect(requestTo(BASE + "getMe"))
        .andRespond(
            withSuccess(
                """
                {"ok": true, "result": {"id": 9, "is_bot": true, "username": "tripmate_bot"}}
                """,
                MediaType.APPLICATION_JSON));

    assertThat(client.username()).contains("tripmate_bot");
    assertThat(client.username()).contains("tripmate_bot");
    server.verify();
  }

  @Test
  void theUsernameIsUnknownWhileTelegramFails() {
    server.expect(requestTo(BASE + "getMe")).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

    assertThat(client.username()).isEmpty();
  }

  @Test
  void deleteWebhookCallsItsMethod() {
    server
        .expect(requestTo(BASE + "deleteWebhook"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withSuccess("{\"ok\": true, \"result\": true}", MediaType.APPLICATION_JSON));

    client.deleteWebhook();

    server.verify();
  }

  @Test
  void getUpdatesSendsTheOffsetAndTheTimeoutAndParsesTheUpdates() {
    server
        .expect(requestTo(BASE + "getUpdates"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().contentType(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.offset").value(12))
        .andExpect(jsonPath("$.timeout").value(30))
        .andExpect(jsonPath("$.allowed_updates[0]").value("message"))
        .andExpect(jsonPath("$.allowed_updates[1]").value("my_chat_member"))
        .andRespond(withSuccess(UPDATES, MediaType.APPLICATION_JSON));

    List<Update> updates = client.getUpdates(12, 30);

    assertThat(updates).hasSize(2);
    Update first = updates.get(0);
    assertThat(first.updateId()).isEqualTo(10L);
    assertThat(first.message().text()).isEqualTo("/start abc");
    assertThat(first.message().chat().id()).isEqualTo(77L);
    assertThat(first.message().chat().type()).isEqualTo("private");
    assertThat(first.message().from().username()).isEqualTo("ana");
    assertThat(first.myChatMember()).isNull();
    Update second = updates.get(1);
    assertThat(second.message()).isNull();
    assertThat(second.myChatMember().chat().title()).isEqualTo("Rome trip");
    assertThat(second.myChatMember().newChatMember().status()).isEqualTo("administrator");
    assertThat(second.myChatMember().from().id()).isEqualTo(77L);
    server.verify();
  }

  @Test
  void getUpdatesWithoutNewUpdatesIsAnEmptyList() {
    server
        .expect(requestTo(BASE + "getUpdates"))
        .andRespond(withSuccess("{\"ok\": true, \"result\": []}", MediaType.APPLICATION_JSON));

    assertThat(client.getUpdates(0, 30)).isEmpty();
  }

  @Test
  void sendMessageSendsTheChatAndTheText() {
    server
        .expect(requestTo(BASE + "sendMessage"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(jsonPath("$.chat_id").value(77))
        .andExpect(jsonPath("$.text").value("Hello Ana"))
        .andRespond(
            withSuccess(
                "{\"ok\": true, \"result\": {\"message_id\": 6, \"date\": 3, \"chat\": {\"id\": 77, \"type\": \"private\"}}}",
                MediaType.APPLICATION_JSON));

    client.sendMessage(77L, "Hello Ana");

    server.verify();
  }

  @Test
  void exportChatInviteLinkSendsTheChatAndReturnsTheLink() {
    server
        .expect(requestTo(BASE + "exportChatInviteLink"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(jsonPath("$.chat_id").value(-100))
        .andRespond(
            withSuccess(
                "{\"ok\": true, \"result\": \"https://t.me/+abc\"}", MediaType.APPLICATION_JSON));

    assertThat(client.exportChatInviteLink(-100L)).isEqualTo("https://t.me/+abc");
    server.verify();
  }

  @Test
  void exportChatInviteLinkFailsWhenTheBotIsNotAnAdministrator() {
    server
        .expect(requestTo(BASE + "exportChatInviteLink"))
        .andRespond(
            withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(
                    "{\"ok\": false, \"error_code\": 400,"
                        + " \"description\": \"Bad Request: not enough rights\"}"));

    assertThatThrownBy(() -> client.exportChatInviteLink(-100L))
        .isInstanceOf(TelegramApiException.class)
        .hasMessageContaining("not enough rights")
        .hasMessageNotContaining(TOKEN);
  }

  @Test
  void getUpdatesParsesTheMigrationOfAGroup() {
    server
        .expect(requestTo(BASE + "getUpdates"))
        .andRespond(
            withSuccess(
                """
                {"ok": true, "result": [{"update_id": 1, "message": {"message_id": 2,
                  "chat": {"id": -100, "type": "group"}, "migrate_to_chat_id": -1000000000100}}]}
                """,
                MediaType.APPLICATION_JSON));

    assertThat(client.getUpdates(0, 30).get(0).message().migrateToChatId())
        .isEqualTo(-1_000_000_000_100L);
  }

  @Test
  void aConflictIsMappedWithTheDescriptionOfTelegram() {
    server
        .expect(requestTo(BASE + "getUpdates"))
        .andRespond(
            withStatus(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_JSON)
                .body(
                    "{\"ok\": false, \"error_code\": 409, \"description\": \"Conflict: terminated by other getUpdates request\"}"));

    assertThatThrownBy(() -> client.getUpdates(0, 30))
        .isInstanceOfSatisfying(
            TelegramApiException.class,
            e -> {
              assertThat(e.isConflict()).isTrue();
              assertThat(e.isTokenRejected()).isFalse();
              assertThat(e.getStatus()).isEqualTo(409);
              assertThat(e.getMethod()).isEqualTo("getUpdates");
              assertThat(e.getMessage()).contains("terminated by other getUpdates request");
            });
  }

  @Test
  void anUnknownTokenIsReportedAsRejected() {
    server
        .expect(requestTo(BASE + "getMe"))
        .andRespond(
            withStatus(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"ok\": false, \"error_code\": 401, \"description\": \"Unauthorized\"}"));

    assertThatThrownBy(() -> client.getMe())
        .isInstanceOfSatisfying(
            TelegramApiException.class, e -> assertThat(e.isTokenRejected()).isTrue());
  }

  @Test
  void aServerErrorWithAnHtmlBodyIsMappedWithoutDescription() {
    server
        .expect(requestTo(BASE + "getUpdates"))
        .andRespond(
            withStatus(HttpStatus.BAD_GATEWAY)
                .contentType(MediaType.TEXT_HTML)
                .body("<html>Bad gateway</html>"));

    assertThatThrownBy(() -> client.getUpdates(0, 30))
        .isInstanceOfSatisfying(
            TelegramApiException.class,
            e -> {
              assertThat(e.getStatus()).isEqualTo(502);
              assertThat(e.isConflict()).isFalse();
              assertThat(e.isTokenRejected()).isFalse();
              assertThat(e.getMessage()).doesNotContain("html");
            });
  }

  @Test
  void anAnswerWithOkFalseIsAnError() {
    server
        .expect(requestTo(BASE + "sendMessage"))
        .andRespond(
            withSuccess(
                "{\"ok\": false, \"error_code\": 400, \"description\": \"Bad Request: chat not found\"}",
                MediaType.APPLICATION_JSON));

    assertThatThrownBy(() -> client.sendMessage(1L, "Hi"))
        .isInstanceOfSatisfying(
            TelegramApiException.class, e -> assertThat(e.getStatus()).isEqualTo(400));
  }

  @Test
  void anEmptyAnswerIsAnError() {
    server.expect(requestTo(BASE + "getMe")).andRespond(withSuccess());

    assertThatThrownBy(() -> client.getMe())
        .isInstanceOfSatisfying(
            TelegramApiException.class, e -> assertThat(e.getStatus()).isZero());
  }

  @Test
  void aNetworkErrorHasNoCauseAndNeverTheToken() {
    server
        .expect(requestTo(BASE + "getUpdates"))
        .andRespond(
            withException(
                new IOException("Connection reset for https://api.telegram.org/bot" + TOKEN)));

    assertThatThrownBy(() -> client.getUpdates(0, 30))
        .isInstanceOfSatisfying(
            TelegramApiException.class,
            e -> {
              assertThat(e.getStatus()).isZero();
              assertThat(e.getCause()).isNull();
              assertThat(e.getMessage())
                  .doesNotContain("test-token")
                  .doesNotContain("api.telegram");
            });
  }

  @Test
  void theTokenIsNeverLoggedNorInAnExceptionMessage() {
    server
        .expect(requestTo(BASE + "getMe"))
        .andRespond(
            withSuccess(
                "{\"ok\": true, \"result\": {\"id\": 9, \"is_bot\": true, \"first_name\": \"Bot\"}}",
                MediaType.APPLICATION_JSON));
    server
        .expect(requestTo(BASE + "getUpdates"))
        .andRespond(
            withStatus(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"ok\": false, \"error_code\": 409, \"description\": \"Conflict\"}"));
    server
        .expect(requestTo(BASE + "sendMessage"))
        .andRespond(withException(new IOException("failed for " + BASE + "sendMessage")));

    client.getMe();
    assertThatThrownBy(() -> client.getUpdates(0, 30))
        .satisfies(e -> assertThat(e.getMessage()).doesNotContain("test-token"));
    assertThatThrownBy(() -> client.sendMessage(1L, "Hi"))
        .satisfies(e -> assertThat(e.getMessage()).doesNotContain("test-token"));

    assertThat(appender.list).isNotEmpty();
    assertThat(appender.list)
        .allSatisfy(
            event -> {
              assertThat(event.getFormattedMessage()).doesNotContain("test-token");
              assertThat(event.getThrowableProxy()).isNull();
            });
  }
}
