package com.ruben.backend.notification.service;

import com.ruben.backend.notification.config.MailProperties;
import com.ruben.backend.notification.event.ItineraryChangedEvent;
import com.ruben.backend.notification.event.ParticipantJoinedEvent;
import com.ruben.backend.notification.event.ParticipantLeftEvent;
import com.ruben.backend.notification.event.TripDatesChangedEvent;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Writes the messages that tell a trip's Telegram group what changed (A6), each ending with
 * `{publicUrl}/trips/{tripId}`. The Spanish texts are in the resource
 * `telegram/trip-changes.properties`; a missing one stops the application at start-up. They are
 * plain text, sent without a parse mode, so a name is shown as it was typed.
 */
@Component
public class TripChangeComposer {

  private static final String RESOURCE = "telegram/trip-changes.properties";
  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
  private static final List<String> REQUIRED =
      List.of(
          "dates",
          "activity.created",
          "activity.updated",
          "activity.deleted",
          "participant.joined",
          "participant.left",
          "participant.removed",
          "link");

  private final Properties texts;
  private final String publicUrl;

  @Autowired
  public TripChangeComposer(MailProperties properties) {
    this(properties, readResource());
  }

  TripChangeComposer(MailProperties properties, Properties texts) {
    for (String key : REQUIRED) {
      if (texts.getProperty(key, "").isBlank()) {
        throw new IllegalStateException("Missing Telegram text '" + key + "' in " + RESOURCE);
      }
    }
    this.texts = texts;
    this.publicUrl = TextTemplates.withoutTrailingSlashes(properties.publicUrl().strip());
  }

  public String compose(TripDatesChangedEvent event) {
    return message(
        event.tripId(),
        "dates",
        Map.of(
            "user", TextTemplates.plain(event.changedBy()),
            "oldStart", DATE.format(event.oldStart()),
            "oldEnd", DATE.format(event.oldEnd()),
            "start", DATE.format(event.newStart()),
            "end", DATE.format(event.newEnd())));
  }

  public String compose(ItineraryChangedEvent event) {
    String key =
        switch (event.action()) {
          case CREATED -> "activity.created";
          case UPDATED -> "activity.updated";
          case DELETED -> "activity.deleted";
        };
    String fields =
        event.changedFields().stream()
            .map(field -> texts.getProperty("field." + field, field))
            .collect(Collectors.joining(", "));
    return message(
        event.tripId(),
        key,
        Map.of(
            "user", TextTemplates.plain(event.changedBy()),
            "activity", TextTemplates.plain(event.activityName()),
            "fields", fields));
  }

  public String compose(ParticipantJoinedEvent event) {
    return message(
        event.tripId(),
        "participant.joined",
        Map.of("user", TextTemplates.plain(event.userName())));
  }

  public String compose(ParticipantLeftEvent event) {
    Map<String, String> values = new HashMap<>();
    values.put("user", TextTemplates.plain(event.participantName()));
    if (event.removedBy() == null) {
      return message(event.tripId(), "participant.left", values);
    }
    values.put("by", TextTemplates.plain(event.removedBy()));
    return message(event.tripId(), "participant.removed", values);
  }

  private String message(Long tripId, String key, Map<String, String> values) {
    return TextTemplates.fill(texts.getProperty(key).strip(), values)
        + "\n"
        + TextTemplates.fill(
            texts.getProperty("link").strip(), Map.of("tripLink", publicUrl + "/trips/" + tripId));
  }

  private static Properties readResource() {
    Properties texts = new Properties();
    try (var reader =
        new InputStreamReader(
            new ClassPathResource(RESOURCE).getInputStream(), StandardCharsets.UTF_8)) {
      texts.load(reader);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read the Telegram texts " + RESOURCE, e);
    }
    return texts;
  }
}
