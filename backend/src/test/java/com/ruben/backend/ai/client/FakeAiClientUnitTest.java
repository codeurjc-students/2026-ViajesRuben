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

  private final FakeAiClient client = new FakeAiClient();

  @Test
  void answersTheSameTextWhateverIsAsked() {
    String first = client.generate(AiRequestType.GENERATE, "You plan trips", "Rome", false);
    String second = client.generate(AiRequestType.REORGANIZE, "You reorganize", "Move it", false);

    assertThat(first).isNotBlank().isEqualTo(second);
  }

  @Test
  void answersAnEmptyJsonObjectToAJsonRequestThatIsNotAGeneration() {
    assertThat(client.generate(AiRequestType.REORGANIZE, "You reorganize", "Move it", true))
        .isEqualTo("{}");
  }

  @Test
  void answersTwoOrThreeProposalsOnDaysOneAndTwoToAJsonGeneration() throws Exception {
    String answer = client.generate(AiRequestType.GENERATE, "You plan trips", "Rome", true);

    JsonNode proposals = JsonMapper.builder().build().readTree(answer).get("proposals");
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
