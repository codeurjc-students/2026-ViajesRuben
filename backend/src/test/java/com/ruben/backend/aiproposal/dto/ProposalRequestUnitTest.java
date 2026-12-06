package com.ruben.backend.aiproposal.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("A1")
class ProposalRequestUnitTest {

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

  @Test
  void preferencesOfUpToTheMaximumLengthAreValid() {
    assertThat(validator.validate(new ProposalRequest("a".repeat(1000)))).isEmpty();
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   ", "\n\t"})
  void missingOrBlankPreferencesAreInvalid(String preferences) {
    assertThat(validator.validate(new ProposalRequest(preferences))).hasSize(1);
  }

  @Test
  void preferencesOverTheMaximumLengthAreInvalid() {
    assertThat(validator.validate(new ProposalRequest("a".repeat(1001)))).hasSize(1);
  }
}
