package com.ruben.backend.notification.event;

/**
 * Published when the invite link of a trip's Telegram group was stored after linking it, so that
 * the participants get it once the transaction has committed (A5). It carries the id only.
 */
public record GroupInviteLinkStoredEvent(Long tripId) {}
