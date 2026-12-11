package com.ruben.backend.trip.dto;

import java.time.Instant;

/** The one-time link that creates the trip's Telegram group, and when it stops working. */
public record TripTelegramLinkDTO(String url, Instant expiresAt) {}
