package com.ruben.backend.aiproposal.dto;

import java.util.List;

/** The proposals for a trip, at least one. */
public record ProposalListDTO(List<ActivityProposalDTO> proposals) {}
