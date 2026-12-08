package com.ruben.backend.aiproposal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.activity.dto.ActivityRequest;
import com.ruben.backend.ai.client.FakeAiClient;
import com.ruben.backend.ai.entity.AiRequestType;
import com.ruben.backend.aiproposal.dto.ActivityProposalDTO;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * Accepting a proposal is creating an activity with it, so what the fake provider proposes must be
 * accepted by the validation of the create-activity endpoint.
 */
@Tag("A1")
class FakeProposalActivityRequestUnitTest {

  private static final LocalDate START = LocalDate.of(2027, 7, 10);
  // The shortest trip in which every fake proposal fits.
  private static final LocalDate END = START.plusDays(1);

  @Test
  void everyFakeProposalIsAValidActivityRequest() {
    String answer =
        new FakeAiClient(JsonMapper.builder().build())
            .generate(AiRequestType.GENERATE, "", "", true);
    List<ActivityProposalDTO> proposals =
        new ProposalParser(JsonMapper.builder().build()).parse(answer, START, END);

    assertThat(proposals).hasSize(3);
    try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
      Validator validator = factory.getValidator();
      for (ActivityProposalDTO proposal : proposals) {
        ActivityRequest request = toRequest(proposal);

        assertThat(validator.validate(request)).as(proposal.name()).isEmpty();
        assertThat(request.date()).as(proposal.name()).isBetween(START, END);
      }
    }
  }

  private static ActivityRequest toRequest(ActivityProposalDTO proposal) {
    return new ActivityRequest(
        proposal.name(),
        proposal.date(),
        proposal.startTime(),
        proposal.endTime(),
        proposal.location(),
        proposal.description(),
        proposal.cost(),
        proposal.category());
  }
}
