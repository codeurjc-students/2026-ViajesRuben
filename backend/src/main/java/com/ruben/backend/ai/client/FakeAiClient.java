package com.ruben.backend.ai.client;

import com.ruben.backend.ai.entity.AiRequestType;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Provider without network and with deterministic answers, used by the tests and when there is no
 * API key.
 */
public class FakeAiClient implements AiClient {

  static final String MODEL = "fake";
  static final String TEXT_ANSWER = "This is an answer from the fake AI provider.";

  /**
   * The itinerary proposals of any trip: days 1 and 2 only, so that they fit in every trip that
   * lasts at least two days, and the ones on day 1 in every trip.
   */
  static final String GENERATE_JSON_ANSWER =
      """
      {"proposals": [
        {"day": 1, "name": "Walk through the old town", "startTime": "10:00", "endTime": "12:00",
         "location": "Old town", "description": "A relaxed walk through the historic centre.",
         "cost": 0, "category": "SIGHTSEEING"},
        {"day": 1, "name": "Lunch at a local restaurant", "startTime": "14:00",
         "endTime": "15:30", "location": "City centre",
         "description": "Typical dishes of the region.", "cost": 25.00, "category": "FOOD"},
        {"day": 2, "name": "Museum visit", "startTime": "10:00", "endTime": "13:00",
         "location": "Main museum", "description": "The main collection of the city.",
         "cost": 12.50, "category": "SIGHTSEEING"}
      ]}
      """;

  private static final int FIRST_MINUTE = 8 * 60;
  private static final int LAST_MINUTE = 23 * 60 + 59;
  private static final int DEFAULT_MINUTES = 60;
  private static final String END_TIME = "endTime";

  private final JsonMapper jsonMapper;

  public FakeAiClient(JsonMapper jsonMapper) {
    this.jsonMapper = jsonMapper;
  }

  @Override
  public String generate(
      AiRequestType type, String systemInstruction, String userPrompt, boolean jsonResponse) {
    if (!jsonResponse) {
      return TEXT_ANSWER;
    }
    return type == AiRequestType.GENERATE ? GENERATE_JSON_ANSWER : reorganization(userPrompt);
  }

  /**
   * Moves every activity with a conflict to the last day of the trip, one after another, from 08:00
   * or from the end of what that day already has. Each keeps its length (an hour without times). No
   * change is given for what would not fit before midnight, nor for a prompt that cannot be read.
   */
  private String reorganization(String userPrompt) {
    List<Map<String, Object>> changes = new ArrayList<>();
    try {
      JsonNode prompt = jsonMapper.readTree(userPrompt);
      long days = prompt.path("days").asLong(0);
      int next = FIRST_MINUTE;
      for (JsonNode activity : prompt.path("activities")) {
        if (activity.path("conflicts").isEmpty()
            && activity.path("day").asLong(0) == days
            && activity.path(END_TIME).isString()) {
          next = Math.max(next, minuteOf(activity.path(END_TIME)));
        }
      }
      for (JsonNode activity : prompt.path("activities")) {
        if (!activity.path("conflicts").isEmpty()) {
          int end = next + minutesOf(activity);
          if (end > LAST_MINUTE) {
            break;
          }
          Map<String, Object> change = new LinkedHashMap<>();
          change.put("activityId", activity.path("id").asLong(0));
          change.put("day", days);
          change.put("startTime", format(next));
          change.put(END_TIME, format(end));
          changes.add(change);
          next = end;
        }
      }
    } catch (JacksonException e) {
      changes.clear();
    }
    return jsonMapper.writeValueAsString(Map.of("changes", changes));
  }

  private static int minutesOf(JsonNode activity) {
    JsonNode start = activity.path("startTime");
    JsonNode end = activity.path(END_TIME);
    return start.isString() && end.isString() ? minuteOf(end) - minuteOf(start) : DEFAULT_MINUTES;
  }

  private static int minuteOf(JsonNode time) {
    return (int) ChronoUnit.MINUTES.between(LocalTime.MIN, LocalTime.parse(time.stringValue()));
  }

  private static String format(int minute) {
    return LocalTime.MIN.plusMinutes(minute).format(DateTimeFormatter.ofPattern("HH:mm"));
  }

  @Override
  public String model() {
    return MODEL;
  }
}
