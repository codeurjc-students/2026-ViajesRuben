package com.ruben.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TextTemplatesUnitTest {

  @ParameterizedTest
  @CsvSource({
    "https://x.example/, https://x.example",
    "https://x.example///, https://x.example",
    "https://x.example, https://x.example",
    "https://x.example/app/, https://x.example/app",
    "/, ''",
    "'', ''"
  })
  void onlyTheTrailingSlashesAreRemoved(String url, String expected) {
    assertThat(TextTemplates.withoutTrailingSlashes(url)).isEqualTo(expected);
  }
}
