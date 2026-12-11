package com.ruben.backend.trip.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ruben.backend.trip.service.GroupLinkResult.Outcome;
import java.util.Properties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@Tag("A4")
class TripTelegramRepliesUnitTest {

  private final TripTelegramReplies replies = new TripTelegramReplies();

  @Test
  void theWelcomeNamesTheTrip() {
    assertThat(replies.linked("Roma 2027")).contains("«Roma 2027»").doesNotContain("{0}");
    assertThat(replies.linkedWithoutRights("Roma 2027"))
        .startsWith(replies.linked("Roma 2027"))
        .contains("administrador");
  }

  @ParameterizedTest
  @EnumSource(value = Outcome.class, mode = EnumSource.Mode.EXCLUDE, names = "LINKED")
  void everyFailureHasItsOwnText(Outcome outcome) {
    assertThat(replies.failure(outcome)).isNotBlank();
  }

  @Test
  void aLinkedGroupIsNotAFailure() {
    assertThatThrownBy(() -> replies.failure(Outcome.LINKED))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void aMissingTextStopsTheStart() {
    Properties texts = new Properties();

    assertThatThrownBy(() -> new TripTelegramReplies(texts))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("linked");
  }
}
