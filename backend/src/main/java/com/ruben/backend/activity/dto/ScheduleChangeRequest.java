package com.ruben.backend.activity.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * When one activity of the trip takes place from now on. Null times mean no time. The rest of the
 * activity is not touched.
 */
public record ScheduleChangeRequest(
    @NotNull Long activityId, @NotNull LocalDate date, LocalTime startTime, LocalTime endTime) {

  /** An end time alone says nothing: it needs a start time. */
  @JsonIgnore
  @Schema(hidden = true)
  @AssertTrue(message = "requires startTime")
  public boolean isEndTimeWithStartTime() {
    return endTime == null || startTime != null;
  }

  /** Same-day activities only: the end must be strictly after the start. */
  @JsonIgnore
  @Schema(hidden = true)
  @AssertTrue(message = "must be after startTime")
  public boolean isEndTimeAfterStartTime() {
    return startTime == null || endTime == null || endTime.isAfter(startTime);
  }
}
