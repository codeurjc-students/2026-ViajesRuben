package com.ruben.backend.aiproposal.service;

import static com.ruben.backend.aiproposal.service.ReorganizationTestData.END;
import static com.ruben.backend.aiproposal.service.ReorganizationTestData.START;
import static com.ruben.backend.aiproposal.service.ReorganizationTestData.activity;
import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.activity.dto.ActivityDTO;
import com.ruben.backend.aiproposal.dto.ScheduleChangeDTO;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

@Tag("A2")
class ReorganizationParserUnitTest {

  private static final Map<Long, ActivityDTO> CURRENT =
      Map.of(
          1L, activity(1, "Museum", START, "10:00", "12:00"),
          2L, activity(2, "Walk", START, null, null));

  private final ReorganizationParser parser =
      new ReorganizationParser(JsonMapper.builder().build());

  private Optional<List<ScheduleChangeDTO>> parse(String answer) {
    return parser.parse(answer, START, END, CURRENT);
  }

  private List<ScheduleChangeDTO> changes(String... entries) {
    return parse("{\"changes\": [" + String.join(",", entries) + "]}").orElseThrow();
  }

  private static String entry(String id, String day, String start, String end) {
    return "{\"activityId\": %s, \"day\": %s, \"startTime\": %s, \"endTime\": %s}"
        .formatted(id, day, start, end);
  }

  @Test
  void aValidChangeHasTheCurrentAndTheProposedScheduleWithTheDateOfItsDay() {
    assertThat(changes(entry("1", "5", "\"16:00\"", "\"18:00\"")))
        .containsExactly(
            new ScheduleChangeDTO(
                1L,
                "Museum",
                START,
                LocalTime.of(10, 0),
                LocalTime.of(12, 0),
                END,
                LocalTime.of(16, 0),
                LocalTime.of(18, 0)));
  }

  @Test
  void aChangeMayLeaveTheActivityWithoutTimesOrWithOnlyAStart() {
    assertThat(changes(entry("1", "1", "null", "null"), entry("2", "1", "\"09:00\"", "null")))
        .extracting(ScheduleChangeDTO::startTime)
        .containsExactly(null, LocalTime.of(9, 0));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        // unknown or missing activity
        "{\"activityId\": 99, \"day\": 2}",
        "{\"day\": 2}",
        "{\"activityId\": \"1\", \"day\": 2}",
        "7",
        // day outside the trip or not an integer
        "{\"activityId\": 1, \"day\": 0}",
        "{\"activityId\": 1, \"day\": 6}",
        "{\"activityId\": 1, \"day\": 1.5}",
        "{\"activityId\": 1, \"day\": \"2\"}",
        "{\"activityId\": 1}",
        // invalid times
        "{\"activityId\": 1, \"day\": 2, \"startTime\": \"25:00\"}",
        "{\"activityId\": 1, \"day\": 2, \"startTime\": \"9:00\"}",
        "{\"activityId\": 1, \"day\": 2, \"startTime\": 900}",
        // end without start, or not after it
        "{\"activityId\": 1, \"day\": 2, \"endTime\": \"12:00\"}",
        "{\"activityId\": 1, \"day\": 2, \"startTime\": \"12:00\", \"endTime\": \"12:00\"}",
        "{\"activityId\": 1, \"day\": 2, \"startTime\": \"12:00\", \"endTime\": \"11:00\"}",
        // changes nothing
        "{\"activityId\": 1, \"day\": 1, \"startTime\": \"10:00\", \"endTime\": \"12:00\"}",
        "{\"activityId\": 2, \"day\": 1}"
      })
  void anInvalidChangeIsDropped(String entry) {
    assertThat(changes(entry)).isEmpty();
  }

  @Test
  void onlyTheFirstChangeOfAnActivityIsKeptAndTheOtherValidOnesStay() {
    assertThat(
            changes(
                entry("1", "2", "\"10:00\"", "\"12:00\""),
                entry("1", "3", "\"10:00\"", "\"12:00\""),
                entry("2", "4", "null", "null")))
        .extracting(ScheduleChangeDTO::date)
        .containsExactly(START.plusDays(1), START.plusDays(3));
  }

  @Test
  void noChangeIsAnEmptyList() {
    assertThat(parse("{\"changes\": []}")).contains(List.of());
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"not json", "{}", "{\"changes\": {}}", "[]"})
  void anAnswerThatIsNotTheExpectedJsonGivesNothing(String answer) {
    assertThat(parse(answer)).isEmpty();
  }
}
