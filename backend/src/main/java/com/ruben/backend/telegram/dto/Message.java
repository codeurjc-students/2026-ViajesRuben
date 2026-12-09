package com.ruben.backend.telegram.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** A message; `text` is null when it has no text. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Message(
    @JsonProperty("message_id") long messageId, Chat chat, TelegramUser from, String text) {}
