package com.ruben.backend.activity.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("A2")
class ReorganizationRequestUnitTest {

  private static final LocalDate DAY = LocalDate.of(2027, 7, 11);
  private static final LocalTime TEN = LocalTime.of(10, 0);

  private static ValidatorFactory factory;
  private static Validator validator;

  @BeforeAll
  static void createValidator() {
    factory = Validation.buildDefaultValidatorFactory();
    validator = factory.getValidator();
  }

  @AfterAll
  static void closeValidator() {
    factory.close();
  }

  private static List<String> errorsOf(ScheduleChangeRequest... changes) {
    return validator.validate(new ReorganizationRequest(Arrays.asList(changes))).stream()
        .map(violation -> violation.getPropertyPath().toString())
        .toList();
  }

  @Test
  void changesWithBothTimesOnlyAStartOrNoTimesAreValid() {
    assertThat(
            errorsOf(
                new ScheduleChangeRequest(1L, DAY, TEN, TEN.plusHours(1)),
                new ScheduleChangeRequest(2L, DAY, TEN, null),
                new ScheduleChangeRequest(3L, DAY, null, null)))
        .isEmpty();
  }

  @Test
  void theListIsRequiredAndNotEmptyAndHasNoNullEntry() {
    assertThat(validator.validate(new ReorganizationRequest(null))).hasSize(1);
    assertThat(errorsOf()).containsExactly("changes");
    assertThat(errorsOf((ScheduleChangeRequest) null)).hasSize(1);
  }

  @Test
  void theActivityAndTheDateAreRequired() {
    assertThat(errorsOf(new ScheduleChangeRequest(null, null, null, null)))
        .containsExactlyInAnyOrder("changes[0].activityId", "changes[0].date");
  }

  @Test
  void anEndNeedsAStartAndMustBeAfterIt() {
    assertThat(errorsOf(new ScheduleChangeRequest(1L, DAY, null, TEN)))
        .containsExactly("changes[0].endTimeWithStartTime");
    assertThat(errorsOf(new ScheduleChangeRequest(1L, DAY, TEN, TEN)))
        .containsExactly("changes[0].endTimeAfterStartTime");
    assertThat(errorsOf(new ScheduleChangeRequest(1L, DAY, TEN, TEN.minusHours(1))))
        .containsExactly("changes[0].endTimeAfterStartTime");
  }
}
