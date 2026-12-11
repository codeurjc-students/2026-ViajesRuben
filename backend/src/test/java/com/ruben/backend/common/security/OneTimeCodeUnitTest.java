package com.ruben.backend.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("A3")
@Tag("A4")
class OneTimeCodeUnitTest {

  @Test
  void aCodeIsFortyThreeUrlSafeCharactersAndDifferentEveryTime() {
    String code = OneTimeCode.generate();

    assertThat(code).matches("[A-Za-z0-9_-]{43}");
    assertThat(OneTimeCode.isWellFormed(code)).isTrue();
    assertThat(OneTimeCode.generate()).isNotEqualTo(code);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"with space", "semi;colon", "ñ"})
  void anythingElseIsNotACode(String text) {
    assertThat(OneTimeCode.isWellFormed(text)).isFalse();
  }

  @Test
  void aCodeHasAtMostSixtyFourCharacters() {
    assertThat(OneTimeCode.isWellFormed("a".repeat(64))).isTrue();
    assertThat(OneTimeCode.isWellFormed("a".repeat(65))).isFalse();
  }
}
