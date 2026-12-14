package com.ruben.backend.notification.event;

/**
 * Published when a participant leaves a trip or is removed from it (A6). `removedBy` is the name of
 * who removed them, and null when they left.
 */
public record ParticipantLeftEvent(Long tripId, String participantName, String removedBy) {}
