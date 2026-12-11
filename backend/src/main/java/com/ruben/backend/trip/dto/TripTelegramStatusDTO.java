package com.ruben.backend.trip.dto;

/**
 * The Telegram state of a trip, for its creator (A4). It never carries the invite link.
 *
 * @param available false when the application has no Telegram bot
 * @param creatorConnected whether the creator has connected a Telegram account (A3)
 * @param groupLinked whether the trip has a Telegram group
 */
public record TripTelegramStatusDTO(
    boolean available, boolean creatorConnected, boolean groupLinked) {}
