package com.ruben.backend.aiproposal.service;

import com.ruben.backend.activity.dto.ActivityDTO;
import java.time.LocalDate;
import java.time.LocalTime;

/** Activities of the trip from 10 to 14 July 2027 used by the reorganization unit tests. */
final class ReorganizationTestData {

  static final LocalDate START = LocalDate.of(2027, 7, 10);
  static final LocalDate END = LocalDate.of(2027, 7, 14);

  private ReorganizationTestData() {}

  static ActivityDTO activity(long id, String name, LocalDate date, String start, String end) {
    return new ActivityDTO(
        id, 1L, 7L, "Ana", name, null, null, date, time(start), time(end), null, null, null);
  }

  private static LocalTime time(String value) {
    return value == null ? null : LocalTime.parse(value);
  }
}
