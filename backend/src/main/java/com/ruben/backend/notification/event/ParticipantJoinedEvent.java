package com.ruben.backend.notification.event;

/**
 * Published when a user joins a trip whose Telegram group already has an invite link, so that they
 * get it once the transaction has committed (A5). It carries ids only.
 */
public record ParticipantJoinedEvent(Long tripId, Long userId) {}
