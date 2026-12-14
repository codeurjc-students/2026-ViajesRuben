package com.ruben.backend.notification.event;

import java.time.LocalDate;

/** Published when the start or end date of a trip changes, to tell its Telegram group (A6). */
public record TripDatesChangedEvent(
    Long tripId,
    String changedBy,
    LocalDate oldStart,
    LocalDate oldEnd,
    LocalDate newStart,
    LocalDate newEnd) {}
