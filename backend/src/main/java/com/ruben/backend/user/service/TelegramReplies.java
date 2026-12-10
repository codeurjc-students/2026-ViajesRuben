package com.ruben.backend.user.service;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * The texts that the bot answers with. They are in Spanish, in the resource {@code
 * telegram/replies.properties}; a missing one stops the application at start-up.
 */
@Component
public class TelegramReplies {

  private static final String RESOURCE = "telegram/replies.properties";

  private final String connected;
  private final String invalid;
  private final String alreadyLinked;
  private final String blocked;
  private final String help;

  @Autowired
  public TelegramReplies() {
    this(readResource());
  }

  TelegramReplies(Properties texts) {
    this.connected = required(texts, "connected");
    this.invalid = required(texts, "invalid");
    this.alreadyLinked = required(texts, "alreadyLinked");
    this.blocked = required(texts, "blocked");
    this.help = required(texts, "help");
  }

  /** The answer to a link code. */
  public String forResult(LinkResult result) {
    return switch (result) {
      case CONNECTED -> connected;
      case INVALID -> invalid;
      case ALREADY_LINKED -> alreadyLinked;
      case BLOCKED -> blocked;
    };
  }

  /** How to connect, for any message without a code. */
  public String help() {
    return help;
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
