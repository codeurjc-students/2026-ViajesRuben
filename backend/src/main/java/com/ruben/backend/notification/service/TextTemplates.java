package com.ruben.backend.notification.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;

/** The text templates of the notifications: resources with `{name}` placeholders. */
final class TextTemplates {

  private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\w+)}");

  private TextTemplates() {}

  /**
   * One pass over the template, so a value that looks like a placeholder is never replaced again. A
   * placeholder without a value stays as it is.
   */
  static String fill(String template, Map<String, String> values) {
    Matcher matcher = PLACEHOLDER.matcher(template);
    StringBuilder result = new StringBuilder();
    while (matcher.find()) {
      String value = values.getOrDefault(matcher.group(1), matcher.group());
      matcher.appendReplacement(result, Matcher.quoteReplacement(value));
    }
    matcher.appendTail(result);
    return result.toString();
  }

  /** Names are typed by users: line breaks and other control characters are not kept. */
  static String plain(String text) {
    return text.replaceAll("\\p{Cntrl}+", " ").strip();
  }

  /** The base URL of the links, so that a path starting with a slash can be appended to it. */
  static String withoutTrailingSlashes(String url) {
    int end = url.length();
    while (end > 0 && url.charAt(end - 1) == '/') {
      end--;
    }
    return url.substring(0, end);
  }

  static String read(String resource) {
    try (var input = new ClassPathResource(resource).getInputStream()) {
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read the template " + resource, e);
    }
  }
}
