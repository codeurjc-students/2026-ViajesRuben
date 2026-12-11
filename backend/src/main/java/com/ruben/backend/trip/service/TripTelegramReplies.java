package com.ruben.backend.trip.service;

import com.ruben.backend.trip.service.GroupLinkResult.Outcome;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * The texts that the bot writes in a trip's group. They are in Spanish, in the resource {@code
 * telegram/group-replies.properties}; a missing one stops the application at start-up.
 */
@Component
public class TripTelegramReplies {

  private static final String RESOURCE = "telegram/group-replies.properties";

  private final String linked;
  private final String makeAdmin;
  private final String invalid;
  private final String notCreator;
  private final String tripHasGroup;
  private final String groupInUse;

  @Autowired
  public TripTelegramReplies() {
    this(readResource());
  }

  TripTelegramReplies(Properties texts) {
    this.linked = required(texts, "linked");
    this.makeAdmin = required(texts, "makeAdmin");
    this.invalid = required(texts, "invalid");
    this.notCreator = required(texts, "notCreator");
    this.tripHasGroup = required(texts, "tripHasGroup");
    this.groupInUse = required(texts, "groupInUse");
  }

  /** The welcome message of a group that has just been linked. */
  public String linked(String tripName) {
    return linked.replace("{0}", tripName);
  }

  /** The welcome message plus the request to be made an administrator. */
  public String linkedWithoutRights(String tripName) {
    return linked(tripName) + "\n" + makeAdmin;
  }

  /** Why the group was not linked. */
  public String failure(Outcome outcome) {
    return switch (outcome) {
      case INVALID -> invalid;
      case NOT_CREATOR -> notCreator;
      case TRIP_HAS_GROUP -> tripHasGroup;
      case GROUP_IN_USE -> groupInUse;
      case LINKED -> throw new IllegalArgumentException("A linked group is not a failure");
    };
  }

  private static String required(Properties texts, String key) {
    String text = texts.getProperty(key);
    if (text == null || text.isBlank()) {
      throw new IllegalStateException("Missing Telegram reply '" + key + "' in " + RESOURCE);
    }
    return text.strip();
  }

  private static Properties readResource() {
    Properties texts = new Properties();
    try (var reader =
        new InputStreamReader(
            new ClassPathResource(RESOURCE).getInputStream(), StandardCharsets.UTF_8)) {
      texts.load(reader);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read the Telegram replies " + RESOURCE, e);
    }
    return texts;
  }
}
