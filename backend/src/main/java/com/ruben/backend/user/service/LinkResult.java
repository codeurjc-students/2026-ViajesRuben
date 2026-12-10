package com.ruben.backend.user.service;

/** What happened when a Telegram account tried to use a link code. */
public enum LinkResult {
  CONNECTED,
  /** Unknown, already used or expired code. */
  INVALID,
  BLOCKED,
  /** That Telegram account belongs to another TripMate user. */
  ALREADY_LINKED
}
