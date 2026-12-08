package com.ruben.backend.aiproposal.dto;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * A change that the AI proposes to one activity: when it is now and when it would be. The times are
 * null for an activity without them. Nothing is saved.
 */
public record ScheduleChangeDTO(
    Long activityId,
    String name,
    LocalDate currentDate,
    LocalTime currentStartTime,
    LocalTime currentEndTime,
    LocalDate date,
    LocalTime startTime,
    LocalTime endTime) {}
