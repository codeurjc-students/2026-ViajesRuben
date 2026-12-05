package com.ruben.backend.ai.client;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("A1")
@Tag("A2")
class FakeAiClientUnitTest {

  private final FakeAiClient client = new FakeAiClient();

  @Test
  void answersTheSameTextWhateverIsAsked() {
    String first = client.generate("You plan trips", "Three days in Rome", false);
    String second = client.generate("You reorganize trips", "Move the museum", false);

    assertThat(first).isNotBlank().isEqualTo(second);
  }

  @Test
  void answersAnEmptyJsonObjectWhenJsonIsRequested() {
    assertThat(client.generate("You plan trips", "Three days in Rome", true)).isEqualTo("{}");
  }

  @Test
  void identifiesItselfAsTheFakeModel() {
    assertThat(client.model()).isEqualTo("fake");
  }
}
