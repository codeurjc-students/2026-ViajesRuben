package com.ruben.backend.trip.dto;

/**
 * What the private message of a trip's Telegram group needs (A5). It is not part of the API.
 *
 * <p>The invite link must not end up in a log, so {@link #toString()} leaves it out.
 */
public record GroupInvite(String tripName, String inviteLink) {

  @Override
  public String toString() {
    return "GroupInvite[tripName=" + tripName + "]";
  }
}
