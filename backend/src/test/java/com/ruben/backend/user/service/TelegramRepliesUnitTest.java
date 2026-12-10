package com.ruben.backend.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("A3")
class TelegramRepliesUnitTest {

  private final TelegramReplies replies = new TelegramReplies();

  @Test
  void everyResultAndTheHelpHaveTheirOwnText() {
    List<String> texts =
        Stream.concat(
                Arrays.stream(LinkResult.values()).map(replies::forResult),
                Stream.of(replies.help()))
            .toList();

    assertThat(texts).allSatisfy(text -> assertThat(text).isNotBlank()).doesNotHaveDuplicates();
    assertThat(replies.help()).contains("TripMate");
  }

  @Test
  void aMissingReplyStopsTheStartUp() {
    Properties incomplete = new Properties();
    incomplete.setProperty("connected", "ok");

    assertThatThrownBy(() -> new TelegramReplies(incomplete))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("invalid");
  }
}
