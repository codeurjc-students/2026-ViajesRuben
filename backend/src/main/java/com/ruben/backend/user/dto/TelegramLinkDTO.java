package com.ruben.backend.user.dto;

import java.time.Instant;

/** The one-time link to the bot; it holds the code, so it is only given to its owner. */
public record TelegramLinkDTO(String url, Instant expiresAt) {}
