package com.ruben.backend.telegram.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Membership of a user in a chat: `status` is creator, administrator, member, left, kicked... */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ChatMember(String status, TelegramUser user) {}
