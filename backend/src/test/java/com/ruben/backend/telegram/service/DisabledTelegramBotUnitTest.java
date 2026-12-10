package com.ruben.backend.telegram.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("A3")
@Tag("A4")
@Tag("A5")
@Tag("A6")
class DisabledTelegramBotUnitTest {

  @Test
  void sendingDoesNothingAndDoesNotFail() {
    assertThatCode(() -> new DisabledTelegramBot().sendMessage(42L, "Hello"))
        .doesNotThrowAnyException();
  }

  @Test
  void itHasNoUsername() {
    assertThat(new DisabledTelegramBot().username()).isEmpty();
  }
}
