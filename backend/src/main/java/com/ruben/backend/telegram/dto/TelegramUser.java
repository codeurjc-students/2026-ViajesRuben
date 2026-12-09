package com.ruben.backend.telegram.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** A Telegram user or bot (also the answer of `getMe`). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TelegramUser(
    long id,
    @JsonProperty("is_bot") boolean isBot,
    @JsonProperty("first_name") String firstName,
    String username) {}
