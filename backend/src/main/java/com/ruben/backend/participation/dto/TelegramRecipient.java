package com.ruben.backend.participation.dto;

/** A participant the bot can write to: their user id and their Telegram id. Not part of the API. */
public record TelegramRecipient(Long userId, Long telegramUserId) {}
