package com.ruben.backend.aiproposal.service;

import com.ruben.backend.activity.entity.ActivityCategory;
import com.ruben.backend.aiproposal.dto.ActivityProposalDTO;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the answer of the model, which cannot be trusted: a proposal that does not fit an activity
 * of the trip is dropped, and the valid ones are kept. The model gives the day as a number from 1,
 * and this class turns it into the date.
 */
@Component
public class ProposalParser {

  /** At most this many proposals are kept, whatever the model answers. */
  static final int MAX_PROPOSALS = 10;

  // The same limits as ActivityRequest and the activity table.
  private static final int MAX_NAME_LENGTH = 100;
  private static final int MAX_LOCATION_LENGTH = 200;
  private static final int MAX_DESCRIPTION_LENGTH = 2000;
  private static final BigDecimal MAX_COST = new BigDecimal("99999999.99");

  private static final DateTimeFormatter TIME_FORMAT =
      DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT);

  private static final Logger log = LoggerFactory.getLogger(ProposalParser.class);

  private final JsonMapper jsonMapper;

  public ProposalParser(JsonMapper jsonMapper) {
    this.jsonMapper = jsonMapper;
  }

  /**
   * The valid proposals of the answer, in order, with their dates inside the trip.
   *
   * @return the proposals, or an empty list if the answer is not the expected JSON or has none
   *     valid
   */
  public List<ActivityProposalDTO> parse(String answer, LocalDate startDate, LocalDate endDate) {
    JsonNode proposals = proposalsOf(answer);
    if (proposals == null) {
      return List.of();
    }
    long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
    List<ActivityProposalDTO> valid = new ArrayList<>();
    for (JsonNode node : proposals) {
      if (valid.size() == MAX_PROPOSALS) {
        break;
      }
      toProposal(node, startDate, days).ifPresent(valid::add);
    }
    if (valid.size() < proposals.size()) {
      log.warn("The AI answered {} proposals and {} are valid", proposals.size(), valid.size());
    }
    return valid;
  }

  private JsonNode proposalsOf(String answer) {
    if (answer == null) {
      return null;
    }
    try {
      JsonNode proposals = jsonMapper.readTree(answer).get("proposals");
      return proposals != null && proposals.isArray() ? proposals : null;
    } catch (JacksonException e) {
      log.warn("The AI answer is not valid JSON");
      return null;
    }
  }

  private Optional<ActivityProposalDTO> toProposal(JsonNode node, LocalDate startDate, long days) {
    if (!node.isObject()) {
      return Optional.empty();
    }
    try {
      String name = required(text(node, "name"), MAX_NAME_LENGTH);
      String location = optional(text(node, "location"), MAX_LOCATION_LENGTH);
      String description = optional(text(node, "description"), MAX_DESCRIPTION_LENGTH);
      int day = day(node.get("day"), days);
      LocalTime start = time(node.get("startTime"));
      LocalTime end = time(node.get("endTime"));
      if (end != null && (start == null || !end.isAfter(start))) {
        return Optional.empty();
      }
      return Optional.of(
          new ActivityProposalDTO(
              name,
              startDate.plusDays(day - 1L),
              start,
              end,
              location,
              description,
              cost(node.get("cost")),
              category(text(node, "category"))));
    } catch (InvalidProposalException e) {
      return Optional.empty();
    }
  }

  /** Why a proposal is dropped does not matter to the caller, only that it is. */
  private static final class InvalidProposalException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    InvalidProposalException() {
      super(null, null, false, false);
    }
  }

  private static String required(String value, int maxLength) {
    if (value == null || value.length() > maxLength) {
      throw new InvalidProposalException();
    }
    return value;
  }

  private static String optional(String value, int maxLength) {
    return value == null ? null : required(value, maxLength);
  }

  private static int day(JsonNode value, long days) {
    if (value == null
        || !value.isIntegralNumber()
        || !value.canConvertToInt()
        || value.intValue() < 1
        || value.intValue() > days) {
      throw new InvalidProposalException();
    }
    return value.intValue();
  }

  /** The text of a field, trimmed; null if it is missing, blank or not a text. */
  private static String text(JsonNode node, String field) {
    JsonNode value = node.get(field);
    if (value == null || !value.isString()) {
      return null;
    }
    String trimmed = value.stringValue().trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  /** Null if the time is missing. */
  private static LocalTime time(JsonNode value) {
    if (value == null || value.isNull()) {
      return null;
    }
    try {
      return LocalTime.parse(value.isString() ? value.stringValue().trim() : "", TIME_FORMAT);
    } catch (DateTimeParseException e) {
      throw new InvalidProposalException();
    }
  }

  /** Null if the cost is missing. */
  private static BigDecimal cost(JsonNode value) {
    if (value == null || value.isNull()) {
      return null;
    }
    if (!value.isNumber() || value.decimalValue().signum() < 0) {
      throw new InvalidProposalException();
    }
    BigDecimal rounded = value.decimalValue().setScale(2, RoundingMode.HALF_UP);
    if (rounded.compareTo(MAX_COST) > 0) {
      throw new InvalidProposalException();
    }
    return rounded;
  }

  /** An unknown category is not a reason to drop the proposal: the category is optional. */
  private static ActivityCategory category(String value) {
    if (value == null) {
      return null;
    }
    try {
      return ActivityCategory.valueOf(value.toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      return null;
    }
  }
}
