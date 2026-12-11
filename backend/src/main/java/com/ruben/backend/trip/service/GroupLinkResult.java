package com.ruben.backend.trip.service;

/**
 * What happened when the bot received a group code. The trip's id and name are only given when it
 * was linked.
 */
public record GroupLinkResult(Outcome outcome, Long tripId, String tripName) {

  public enum Outcome {
    LINKED,
    /** Unknown, malformed, already used or expired code. */
    INVALID,
    /** The sender is not the Telegram account of the trip's creator. */
    NOT_CREATOR,
    TRIP_HAS_GROUP,
    /** The chat is already the group of another trip. */
    GROUP_IN_USE
  }

  static GroupLinkResult failed(Outcome outcome) {
    return new GroupLinkResult(outcome, null, null);
  }
}
