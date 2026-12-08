package com.ruben.backend.aiproposal.service;

import com.ruben.backend.activity.dto.ActivityDTO;
import com.ruben.backend.aiproposal.dto.ScheduleChangeDTO;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the reorganization answered by the model, which cannot be trusted: a change that cannot be
 * applied to the trip is dropped, and the valid ones are kept.
 */
@Component
public class ReorganizationParser {

  private static final DateTimeFormatter TIME_FORMAT =
      DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT);

  private static final Logger log = LoggerFactory.getLogger(ReorganizationParser.class);

  private final JsonMapper jsonMapper;

  public ReorganizationParser(JsonMapper jsonMapper) {
    this.jsonMapper = jsonMapper;
  }

  /**
   * The valid changes of the answer, in order. Dropped: an unknown activity, a second change of the
   * same activity, a day outside the trip, an invalid time, an end without a start or not after it,
   * and a change that changes nothing.
   *
   * @param current the activities of the trip, by id
   * @return the changes, possibly none, or an empty optional if the answer is not the expected JSON
   */
  public Optional<List<ScheduleChangeDTO>> parse(
      String answer, LocalDate startDate, LocalDate endDate, Map<Long, ActivityDTO> current) {
    JsonNode changes = changesOf(answer);
    if (changes == null) {
      return Optional.empty();
    }
    long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
    Set<Long> seen = new HashSet<>();
    List<ScheduleChangeDTO> valid = new ArrayList<>();
    for (JsonNode node : changes) {
      ActivityDTO activity = activityOf(node, current);
      if (activity != null && seen.add(activity.id())) {
        toChange(node, activity, startDate, days).ifPresent(valid::add);
      }
    }
    if (valid.size() < changes.size()) {
      log.warn("The AI answered {} changes and {} are valid", changes.size(), valid.size());
    }
    return Optional.of(valid);
  }

  private JsonNode changesOf(String answer) {
    if (answer == null) {
      return null;
    }
    try {
      JsonNode changes = jsonMapper.readTree(answer).get("changes");
      return changes != null && changes.isArray() ? changes : null;
    } catch (JacksonException e) {
      log.warn("The AI answer is not valid JSON");
      return null;
    }
  }

  /** The activity that the entry changes; null if it names none of the trip. */
  private static ActivityDTO activityOf(JsonNode node, Map<Long, ActivityDTO> current) {
    if (!node.isObject()) {
      return null;
    }
    JsonNode id = node.get("activityId");
    if (id == null || !id.isIntegralNumber() || !id.canConvertToLong()) {
      return null;
    }
    return current.get(id.longValue());
  }

  private static Optional<ScheduleChangeDTO> toChange(
      JsonNode node, ActivityDTO activity, LocalDate startDate, long days) {
    JsonNode day = node.get("day");
    if (day == null
        || !day.isIntegralNumber()
        || !day.canConvertToLong()
        || day.longValue() < 1
        || day.longValue() > days) {
      return Optional.empty();
    }
    LocalTime start;
    LocalTime end;
    try {
      start = time(node.get("startTime"));
      end = time(node.get("endTime"));
    } catch (DateTimeParseException e) {
      return Optional.empty();
    }
    if (end != null && (start == null || !end.isAfter(start))) {
      return Optional.empty();
    }
    LocalDate date = startDate.plusDays(day.longValue() - 1);
    if (date.equals(activity.date())
        && Objects.equals(start, activity.startTime())
        && Objects.equals(end, activity.endTime())) {
      return Optional.empty();
    }
    return Optional.of(
        new ScheduleChangeDTO(
            activity.id(),
            activity.name(),
            activity.date(),
            activity.startTime(),
            activity.endTime(),
            date,
            start,
            end));
  }

  /** Null if the time is missing. */
  private static LocalTime time(JsonNode value) {
    if (value == null || value.isNull()) {
      return null;
    }
    return LocalTime.parse(value.isString() ? value.stringValue().trim() : "", TIME_FORMAT);
  }
}
