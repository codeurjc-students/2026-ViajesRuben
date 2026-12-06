package com.ruben.backend.aiproposal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * What the group wants from the trip, in free text. The destination, the dates and the budget come
 * from the trip itself, so they are not asked again.
 */
public record ProposalRequest(
    @NotBlank @Size(max = ProposalRequest.MAX_PREFERENCES_LENGTH) String preferences) {

  public static final int MAX_PREFERENCES_LENGTH = 1000;
}
