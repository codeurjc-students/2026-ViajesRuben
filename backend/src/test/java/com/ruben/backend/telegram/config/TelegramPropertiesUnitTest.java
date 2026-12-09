package com.ruben.backend.telegram.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("A3")
@Tag("A4")
@Tag("A5")
@Tag("A6")
class TelegramPropertiesUnitTest {

  @Test
  void toStringShowsTheUsernameButNotTheToken() {
    TelegramProperties properties = new TelegramProperties("123:secret-token", "tripmate_bot");

    assertThat(properties.toString()).contains("tripmate_bot").doesNotContain("secret-token");
  }
}
