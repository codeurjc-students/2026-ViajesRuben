package com.ruben.backend.activity.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** The changes of a reorganization that the creator reviewed and accepted (A2). */
public record ReorganizationRequest(
    @NotEmpty List<@NotNull @Valid ScheduleChangeRequest> changes) {}
