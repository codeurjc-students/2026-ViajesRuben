package com.ruben.backend.aiproposal.dto;

import java.util.List;

/** The reorganization that the AI proposes; the list is empty when it proposes no change. */
public record ReorganizationDTO(List<ScheduleChangeDTO> changes) {}
