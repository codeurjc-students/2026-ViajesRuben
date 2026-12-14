package com.ruben.backend.notification.event;

/**
 * Published when a user joins a trip. Once the transaction has committed they get the trip's group
 * invite (A5) and the group is told that they joined (A6).
 */
public record ParticipantJoinedEvent(Long tripId, Long userId, String userName) {}
