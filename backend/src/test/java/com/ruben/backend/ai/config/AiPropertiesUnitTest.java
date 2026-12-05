package com.ruben.backend.ai.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("A1")
@Tag("A2")
class AiPropertiesUnitTest {

  @Test
  void doesNotPrintTheKey() {
    AiProperties properties = new AiProperties("secret-key-123", "gemini-3.5-flash-lite");

    assertThat(properties.toString())
        .contains("gemini-3.5-flash-lite")
        .doesNotContain("secret-key-123");
  }
}
