package com.ruben.backend.aiproposal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.activity.entity.ActivityCategory;
import com.ruben.backend.aiproposal.dto.ActivityProposalDTO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

@Tag("A1")
class ProposalParserUnitTest {

  private static final LocalDate START = LocalDate.of(2027, 7, 10);
  private static final LocalDate END = LocalDate.of(2027, 7, 12);

  private final ProposalParser parser = new ProposalParser(JsonMapper.builder().build());

  private List<ActivityProposalDTO> parse(String proposal) {
    return parser.parse("{\"proposals\": [" + proposal + "]}", START, END);
  }

  @Test
  void aCompleteProposalBecomesAnActivityOfTheTripOnTheRightDate() {
    List<ActivityProposalDTO> result =
        parse(
            """
            {"day": 2, "name": " Museum ", "startTime": "10:00", "endTime": "12:30",
             "location": "Main square", "description": "The old paintings", "cost": 12.5,
             "category": "SIGHTSEEING"}
            """);

    assertThat(result)
        .containsExactly(
            new ActivityProposalDTO(
                "Museum",
                LocalDate.of(2027, 7, 11),
                LocalTime.of(10, 0),
                LocalTime.of(12, 30),
                "Main square",
                "The old paintings",
                new BigDecimal("12.50"),
                ActivityCategory.SIGHTSEEING));
  }

  @Test
  void theFirstAndTheLastDayAreInsideTheTrip() {
    List<ActivityProposalDTO> result =
        parse("{\"day\": 1, \"name\": \"First\"}, {\"day\": 3, \"name\": \"Last\"}");

    assertThat(result).extracting(ActivityProposalDTO::date).containsExactly(START, END);
  }

  @Test
  void onlyTheNameAndTheDayAreRequired() {
    List<ActivityProposalDTO> result = parse("{\"day\": 1, \"name\": \"Walk\"}");

    assertThat(result)
        .containsExactly(
            new ActivityProposalDTO("Walk", START, null, null, null, null, null, null));
  }

  @Test
  void blankTextFieldsBecomeNull() {
    List<ActivityProposalDTO> result =
        parse("{\"day\": 1, \"name\": \"Walk\", \"location\": \"  \", \"description\": \"\"}");

    assertThat(result.get(0).location()).isNull();
    assertThat(result.get(0).description()).isNull();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "{\"day\": 1}",
        "{\"day\": 1, \"name\": \"  \"}",
        "{\"day\": 1, \"name\": 5}",
        "{\"name\": \"No day\"}",
        "{\"day\": 0, \"name\": \"Before\"}",
        "{\"day\": 4, \"name\": \"After the trip\"}",
        "{\"day\": 1.5, \"name\": \"Not a whole day\"}",
        "{\"day\": \"1\", \"name\": \"Day as text\"}",
        "{\"day\": 99999999999, \"name\": \"Huge day\"}",
        "{\"day\": 1, \"name\": \"Bad time\", \"startTime\": \"25:00\"}",
        "{\"day\": 1, \"name\": \"Bad time\", \"startTime\": \"10h\"}",
        "{\"day\": 1, \"name\": \"Bad time\", \"startTime\": 10}",
        "{\"day\": 1, \"name\": \"End alone\", \"endTime\": \"12:00\"}",
        "{\"day\": 1, \"name\": \"Same time\", \"startTime\": \"10:00\", \"endTime\": \"10:00\"}",
        "{\"day\": 1, \"name\": \"Backwards\", \"startTime\": \"12:00\", \"endTime\": \"10:00\"}",
        "{\"day\": 1, \"name\": \"Negative\", \"cost\": -1}",
        "{\"day\": 1, \"name\": \"Not a number\", \"cost\": \"cheap\"}",
        "{\"day\": 1, \"name\": \"Too expensive\", \"cost\": 100000000}",
        "\"not an object\"",
        "5",
        "null"
      })
  void anInvalidProposalIsDropped(String proposal) {
    assertThat(parse(proposal)).isEmpty();
  }

  @Test
  void textsOverTheLimitsOfAnActivityAreDropped() {
    assertThat(parse("{\"day\": 1, \"name\": \"" + "a".repeat(101) + "\"}")).isEmpty();
    assertThat(parse("{\"day\": 1, \"name\": \"A\", \"location\": \"" + "a".repeat(201) + "\"}"))
        .isEmpty();
    assertThat(
            parse("{\"day\": 1, \"name\": \"A\", \"description\": \"" + "a".repeat(2001) + "\"}"))
        .isEmpty();
    assertThat(parse("{\"day\": 1, \"name\": \"" + "a".repeat(100) + "\"}")).hasSize(1);
  }

  @Test
  void theValidProposalsAreKeptWhenSomeAreInvalid() {
    List<ActivityProposalDTO> result =
        parse(
            "{\"day\": 1, \"name\": \"Good 1\"}, {\"day\": 9, \"name\": \"Bad\"},"
                + " {\"day\": 2, \"name\": \"Good 2\"}");

    assertThat(result).extracting(ActivityProposalDTO::name).containsExactly("Good 1", "Good 2");
  }

  @Test
  void aCostIsRoundedToTwoDecimalsAndZeroIsAllowed() {
    List<ActivityProposalDTO> result =
        parse(
            "{\"day\": 1, \"name\": \"A\", \"cost\": 0}, {\"day\": 1, \"name\": \"B\", \"cost\":"
                + " 3.456}, {\"day\": 1, \"name\": \"C\", \"cost\": 99999999.99}");

    assertThat(result)
        .extracting(ActivityProposalDTO::cost)
        .containsExactly(
            new BigDecimal("0.00"), new BigDecimal("3.46"), new BigDecimal("99999999.99"));
  }

  @Test
  void anUnknownOrMissingCategoryDoesNotDropTheProposal() {
    List<ActivityProposalDTO> result =
        parse(
            "{\"day\": 1, \"name\": \"A\", \"category\": \"Culture\"}, {\"day\": 1, \"name\":"
                + " \"B\", \"category\": \"food\"}, {\"day\": 1, \"name\": \"C\", \"category\":"
                + " 3}");

    assertThat(result)
        .extracting(ActivityProposalDTO::category)
        .containsExactly(null, ActivityCategory.FOOD, null);
  }

  @Test
  void atMostTenProposalsAreKept() {
    String proposals =
        IntStream.rangeClosed(1, 15)
            .mapToObj(i -> "{\"day\": 1, \"name\": \"Activity " + i + "\"}")
            .collect(Collectors.joining(","));

    List<ActivityProposalDTO> result = parse(proposals);

    assertThat(result).hasSize(10);
    assertThat(result.get(9).name()).isEqualTo("Activity 10");
  }

  @Test
  void aOneDayTripKeepsOnlyTheProposalsOfDayOne() {
    List<ActivityProposalDTO> result =
        parser.parse(
            "{\"proposals\": [{\"day\": 1, \"name\": \"A\"}, {\"day\": 2, \"name\": \"B\"}]}",
            START,
            START);

    assertThat(result).extracting(ActivityProposalDTO::name).containsExactly("A");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "not json",
        "[]",
        "{}",
        "{\"proposals\": null}",
        "{\"proposals\": \"none\"}",
        "{\"proposals\": {}}",
        "{\"proposals\": []}"
      })
  void anAnswerThatIsNotTheExpectedJsonHasNoProposals(String answer) {
    assertThat(parser.parse(answer, START, END)).isEmpty();
  }

  @Test
  void aMissingAnswerHasNoProposals() {
    assertThat(parser.parse(null, START, END)).isEmpty();
  }
}
