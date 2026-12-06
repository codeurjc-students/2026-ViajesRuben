package com.ruben.backend.aiproposal.dto;

import com.ruben.backend.activity.entity.ActivityCategory;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * An activity that the AI suggests. It has the fields and the limits of an {@code ActivityRequest},
 * so that accepting it later is creating that activity. Nothing of it is stored.
 */
public record ActivityProposalDTO(
    String name,
    LocalDate date,
    LocalTime startTime,
    LocalTime endTime,
    String location,
    String description,
    BigDecimal cost,
    ActivityCategory category) {}
