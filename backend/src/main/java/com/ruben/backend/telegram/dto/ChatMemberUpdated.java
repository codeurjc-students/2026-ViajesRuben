package com.ruben.backend.telegram.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** The status of the bot in a chat changed (for example, it was added to a group). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ChatMemberUpdated(
    Chat chat, TelegramUser from, @JsonProperty("new_chat_member") ChatMember newChatMember) {}
