package com.ruben.backend.user.dto;

/** Whether the Telegram bot is on and whether the user has connected their Telegram account. */
public record TelegramStatusDTO(boolean available, boolean connected) {}
