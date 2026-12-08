package com.ruben.backend.ai.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.ai.entity.AiRequestType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Tag("A1")
@Tag("A2")
class FakeAiClientUnitTest {

  private final JsonMapper jsonMapper = JsonMapper.builder().build();
  private final FakeAiClient client = new FakeAiClient(jsonMapper);

  @Test
  void answersTheSameTextWhateverIsAsked() {
    String first = client.generate(AiRequestType.GENERATE, "You plan trips", "Rome", false);
    String second = client.generate(AiRequestType.REORGANIZE, "You reorganize", "Move it", false);

    assertThat(first).isNotBlank().isEqualTo(second);
  }

  private String reorganize(String prompt) {
    return client.generate(AiRequestType.REORGANIZE, "You reorganize", prompt, true);
  }

  @Test
  void movesTheConflictedActivitiesToTheLastDayOneAfterAnother() {
    String prompt =
        """
        {"days": 3, "activities": [
          {"id": 1, "day": 1, "startTime": "10:00", "endTime": "12:00",
           "conflicts": [{"type": "OVERLAP", "activityId": 2}]},
          {"id": 2, "day": 1, "startTime": "11:00", "endTime": "11:30",
           "conflicts": [{"type": "OVERLAP", "activityId": 1}]},
          {"id": 3, "day": 5, "startTime": null, "endTime": null,
           "conflicts": [{"type": "OUTSIDE_TRIP_DATES"}]},
          {"id": 4, "day": 2, "startTime": "08:00", "endTime": "09:00", "conflicts": []}
        ]}
        """;

    JsonNode changes = jsonMapper.readTree(reorganize(prompt)).get("changes");

    assertThat(changes)
        .extracting(
            change ->
                "%d d%d %s-%s"
                    .formatted(
                        change.get("activityId").intValue(),
                        change.get("day").intValue(),
                        change.get("startTime").stringValue(),
                        change.get("endTime").stringValue()))
        .containsExactly("1 d3 08:00-10:00", "2 d3 10:00-10:30", "3 d3 10:30-11:30");
    assertThat(reorganize(prompt)).isEqualTo(reorganize(prompt));
  }

  @Test
  void startsAfterWhatTheLastDayAlreadyHasAndStopsBeforeMidnight() {
    String prompt =
        """
        {"days": 1, "activities": [
          {"id": 1, "day": 1, "startTime": "18:00", "endTime": "22:00", "conflicts": []},
          {"id": 2, "day": 4, "startTime": null, "endTime": null,
           "conflicts": [{"type": "OUTSIDE_TRIP_DATES"}]},
          {"id": 3, "day": 4, "startTime": "10:00", "endTime": "12:00",
           "conflicts": [{"type": "OUTSIDE_TRIP_DATES"}]}
        ]}
        """;

    JsonNode changes = jsonMapper.readTree(reorganize(prompt)).get("changes");

    assertThat(changes).hasSize(1);
    assertThat(changes.get(0).get("startTime").stringValue()).isEqualTo("22:00");
    assertThat(changes.get(0).get("endTime").stringValue()).isEqualTo("23:00");
  }

  @Test
  void proposesNoChangeWithoutConflictsOrWhenThePromptCannotBeRead() {
    String noConflicts = "{\"days\": 2, \"activities\": [{\"id\": 1, \"conflicts\": []}]}";

    assertThat(reorganize(noConflicts)).isEqualTo("{\"changes\":[]}");
    assertThat(reorganize("Move it")).isEqualTo("{\"changes\":[]}");
  }

  @Test
  void answersTwoOrThreeProposalsOnDaysOneAndTwoToAJsonGeneration() throws Exception {
    String answer = client.generate(AiRequestType.GENERATE, "You plan trips", "Rome", true);

    JsonNode proposals = jsonMapper.readTree(answer).get("proposals");
    assertThat(proposals).hasSizeBetween(2, 3);
    for (JsonNode proposal : proposals) {
      assertThat(proposal.get("day").intValue()).isBetween(1, 2);
      assertThat(proposal.get("name").stringValue()).isNotBlank();
    }
  }

  @Test
  void answersTheSameProposalsEveryTime() {
    assertThat(client.generate(AiRequestType.GENERATE, "You plan trips", "Rome", true))
        .isEqualTo(client.generate(AiRequestType.GENERATE, "Other", "Paris", true));
  }

  @Test
  void identifiesItselfAsTheFakeModel() {
    assertThat(client.model()).isEqualTo("fake");
  }
}
