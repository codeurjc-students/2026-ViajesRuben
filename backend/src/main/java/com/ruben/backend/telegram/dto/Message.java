package com.ruben.backend.telegram.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * A message; `text` is null when it has no text. `migrateToChatId` is only there when the group of
 * the chat became a supergroup, and is its new chat id.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Message(
    @JsonProperty("message_id") long messageId,
    Chat chat,
    TelegramUser from,
    String text,
    @JsonProperty("migrate_to_chat_id") Long migrateToChatId) {}
