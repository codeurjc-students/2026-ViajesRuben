package com.ruben.backend.ai.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.ai.client.FakeAiClient;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("A1")
@Tag("A2")
class AiConfigUnitTest {

  private final AiConfig config = new AiConfig();

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = "   ")
  void usesTheFakeProviderWithoutAKey(String apiKey) {
    assertThat(config.aiClient(new AiProperties(apiKey, "gemini-3.5-flash-lite")))
        .isInstanceOf(FakeAiClient.class);
  }
}
