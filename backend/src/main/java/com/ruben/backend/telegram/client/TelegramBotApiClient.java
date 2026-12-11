package com.ruben.backend.telegram.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ruben.backend.telegram.dto.TelegramUser;
import com.ruben.backend.telegram.dto.Update;
import com.ruben.backend.telegram.service.TelegramBot;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.DefaultUriBuilderFactory;

/**
 * The Telegram Bot API over HTTPS (`https://api.telegram.org/bot{token}/{method}`). The token is
 * part of the URL, so nothing here logs a URL and no exception keeps the cause of a failed request.
 */
public class TelegramBotApiClient implements TelegramBot {

  private static final Logger log = LoggerFactory.getLogger(TelegramBotApiClient.class);

  private static final String BASE_URL = "https://api.telegram.org";
  private static final List<String> ALLOWED_UPDATES = List.of("message", "my_chat_member");

  private final RestClient restClient;
  private final String token;
  private String username;

  /**
   * @param builder already holds the request factory, with its timeouts
   * @param configuredUsername may be null or blank: then Telegram is asked for it
   */
  public TelegramBotApiClient(RestClient.Builder builder, String token, String configuredUsername) {
    // URI_COMPONENT keeps the colon of the token as it is; the default mode would write it as %3A.
    DefaultUriBuilderFactory uriBuilderFactory = new DefaultUriBuilderFactory(BASE_URL);
    uriBuilderFactory.setEncodingMode(DefaultUriBuilderFactory.EncodingMode.URI_COMPONENT);
    this.restClient = builder.uriBuilderFactory(uriBuilderFactory).build();
    this.token = token;
    this.username = withoutAt(configuredUsername);
  }

  /** The configured name, or the one of `getMe`, which is asked once and kept. */
  @Override
  public synchronized Optional<String> username() {
    if (username == null) {
      try {
        username = getMe().username();
      } catch (TelegramApiException e) {
        log.warn("{}", e.getMessage());
      }
    }
    return Optional.ofNullable(username);
  }

  private static String withoutAt(String name) {
    if (name == null || name.isBlank()) {
      return null;
    }
    String stripped = name.strip();
    return stripped.startsWith("@") ? stripped.substring(1) : stripped;
  }

  /** The bot itself; it checks the token. */
  public TelegramUser getMe() {
    return call("getMe", Map.of(), new ParameterizedTypeReference<ApiResponse<TelegramUser>>() {});
  }

  /** Long polling does not work while a webhook is set. */
  public void deleteWebhook() {
    call("deleteWebhook", Map.of(), new ParameterizedTypeReference<ApiResponse<Boolean>>() {});
  }

  /**
   * @param offset the id of the first update to receive; the ones before it are confirmed
   * @param timeoutSeconds how long Telegram holds the request when there is nothing new
   */
  public List<Update> getUpdates(long offset, int timeoutSeconds) {
    List<Update> updates =
        call(
            "getUpdates",
            Map.of("offset", offset, "timeout", timeoutSeconds, "allowed_updates", ALLOWED_UPDATES),
            new ParameterizedTypeReference<ApiResponse<List<Update>>>() {});
    return updates == null ? List.of() : updates;
  }

  @Override
  public void sendMessage(long chatId, String text) {
    call(
        "sendMessage",
        Map.of("chat_id", chatId, "text", text),
        new ParameterizedTypeReference<ApiResponse<Object>>() {});
  }

  @Override
  public String exportChatInviteLink(long chatId) {
    return call(
        "exportChatInviteLink",
        Map.of("chat_id", chatId),
        new ParameterizedTypeReference<ApiResponse<String>>() {});
  }

  private <T> T call(
      String method, Map<String, ?> body, ParameterizedTypeReference<ApiResponse<T>> type) {
    ApiResponse<T> response;
    try {
      response =
          restClient
              .post()
              // The token is a URI variable, so that it is not part of any template.
              .uri("/bot{token}/{method}", token, method)
              .contentType(MediaType.APPLICATION_JSON)
              .body(body)
              .retrieve()
              .body(type);
    } catch (RestClientResponseException e) {
      throw failure(method, e.getStatusCode().value(), descriptionOf(e));
    } catch (RestClientException e) {
      // Only the kind of error: its message and cause carry the URL.
      throw failure(method, 0, e.getMostSpecificCause().getClass().getSimpleName());
    }
    if (response == null) {
      throw failure(method, 0, "empty answer");
    }
    if (!response.ok()) {
      throw failure(method, response.errorCode() == null ? 0 : response.errorCode(), null);
    }
    return response.result();
  }

  private TelegramApiException failure(String method, int status, String description) {
    log.debug("Telegram {} failed with status {}", method, status);
    return new TelegramApiException(method, status, description);
  }

  /** The description that Telegram puts in its errors, or null if the body is not its JSON. */
  private static String descriptionOf(RestClientResponseException e) {
    try {
      ApiResponse<?> body = e.getResponseBodyAs(ApiResponse.class);
      return body == null ? null : body.description();
    } catch (RuntimeException ignored) {
      return null;
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ApiResponse<T>(
      boolean ok, T result, String description, @JsonProperty("error_code") Integer errorCode) {}
}
