package com.ruben.backend.ai.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.ai.client.AiClient;
import com.ruben.backend.ai.client.FakeAiClient;
import com.ruben.backend.ai.client.GeminiAiClient;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

@Tag("A1")
@Tag("A2")
class AiConfigUnitTest {

  private final AiConfig config = new AiConfig();
  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = "   ")
  void usesTheFakeProviderWithoutAKey(String apiKey) {
    assertThat(config.aiClient(new AiProperties(apiKey, "gemini-3.5-flash-lite"), jsonMapper))
        .isInstanceOf(FakeAiClient.class);
  }

  @Test
  void usesGeminiWithAKey() {
    AiClient client =
        config.aiClient(new AiProperties("test-key\n", "gemini-3.5-flash-lite"), jsonMapper);

    assertThat(client).isInstanceOf(GeminiAiClient.class);
    assertThat(client.model()).isEqualTo("gemini-3.5-flash-lite");
  }
}
