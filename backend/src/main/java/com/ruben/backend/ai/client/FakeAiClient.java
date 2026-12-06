package com.ruben.backend.ai.client;

import com.ruben.backend.ai.entity.AiRequestType;

/**
 * Provider without network and with fixed answers, used by the tests and when there is no API key.
 */
public class FakeAiClient implements AiClient {

  static final String MODEL = "fake";
  static final String TEXT_ANSWER = "This is an answer from the fake AI provider.";
  static final String JSON_ANSWER = "{}";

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

  @Override
  public String generate(
      AiRequestType type, String systemInstruction, String userPrompt, boolean jsonResponse) {
    if (!jsonResponse) {
      return TEXT_ANSWER;
    }
    return type == AiRequestType.GENERATE ? GENERATE_JSON_ANSWER : JSON_ANSWER;
  }

  @Override
  public String model() {
    return MODEL;
  }
}
