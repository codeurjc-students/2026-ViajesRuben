package com.ruben.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ruben.backend.activity.entity.ActivityLogAction;
import com.ruben.backend.notification.config.MailProperties;
import com.ruben.backend.notification.event.ItineraryChangedEvent;
import com.ruben.backend.notification.event.ParticipantJoinedEvent;
import com.ruben.backend.notification.event.ParticipantLeftEvent;
import com.ruben.backend.notification.event.TripDatesChangedEvent;
import java.time.LocalDate;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("A6")
class TripChangeComposerUnitTest {

  private static final MailProperties PROPERTIES =
      new MailProperties("from@example.com", "https://tripmate.example/");
  private static final String LINK = "\nVer el viaje: https://tripmate.example/trips/1";

  private final TripChangeComposer composer = new TripChangeComposer(PROPERTIES);

  private String itinerary(ActivityLogAction action, List<String> changedFields) {
    return composer.compose(
        new ItineraryChangedEvent(1L, "Ana", action, "Colosseum", changedFields));
  }

  @Test
  void aDateChangeSaysWhoAndBothPairsOfDates() {
    TripDatesChangedEvent event =
        new TripDatesChangedEvent(
            1L,
            "Ana",
            LocalDate.of(2027, 7, 10),
            LocalDate.of(2027, 7, 17),
            LocalDate.of(2027, 8, 1),
            LocalDate.of(2027, 8, 5));

    assertThat(composer.compose(event))
        .isEqualTo(
            "Ana ha cambiado las fechas del viaje: del 01/08/2027 al 05/08/2027"
                + " (antes, del 10/07/2027 al 17/07/2027)."
                + LINK);
  }

  @Test
  void anAddedAndADeletedActivityAreNamed() {
    assertThat(itinerary(ActivityLogAction.CREATED, List.of()))
        .isEqualTo("Ana ha añadido la actividad «Colosseum»." + LINK);
    assertThat(itinerary(ActivityLogAction.DELETED, List.of()))
        .isEqualTo("Ana ha eliminado la actividad «Colosseum»." + LINK);
  }

  @Test
  void anEditListsEveryChangedFieldInSpanish() {
    List<String> fields =
        List.of(
            "name",
            "description",
            "location",
            "date",
            "startTime",
            "endTime",
            "cost",
            "category",
            "image");

    assertThat(itinerary(ActivityLogAction.UPDATED, fields))
        .isEqualTo(
            "Ana ha editado la actividad «Colosseum» (nombre, descripción, ubicación, fecha,"
                + " hora de inicio, hora de fin, coste, categoría, imagen)."
                + LINK);
  }

  @Test
  void aFieldWithoutATranslationKeepsItsName() {
    assertThat(itinerary(ActivityLogAction.UPDATED, List.of("other"))).contains("(other).");
  }

  @Test
  void joiningLeavingAndBeingRemovedHaveTheirOwnTexts() {
    assertThat(composer.compose(new ParticipantJoinedEvent(1L, 8L, "Bob")))
        .isEqualTo("Bob se ha unido al viaje." + LINK);
    assertThat(composer.compose(new ParticipantLeftEvent(1L, "Bob", null)))
        .isEqualTo("Bob ha dejado el viaje." + LINK);
    assertThat(composer.compose(new ParticipantLeftEvent(1L, "Bob", "Ana")))
        .isEqualTo("Ana ha quitado a Bob del viaje." + LINK);
  }

  @Test
  void namesKeepNoLineBreaksAndAreNotFilledAgain() {
    String text =
        composer.compose(
            new ItineraryChangedEvent(
                1L, "An\na", ActivityLogAction.CREATED, "A\r\n{user}", List.of()));

    assertThat(text).isEqualTo("An a ha añadido la actividad «A {user}»." + LINK);
  }

  @Test
  void aMissingTextStopsTheStart() {
    Properties texts = new Properties();

    assertThatThrownBy(() -> new TripChangeComposer(PROPERTIES, texts))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("'dates'");
  }
}
