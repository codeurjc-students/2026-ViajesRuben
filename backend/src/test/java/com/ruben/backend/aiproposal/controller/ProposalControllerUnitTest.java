package com.ruben.backend.aiproposal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.ruben.backend.aiproposal.dto.ActivityProposalDTO;
import com.ruben.backend.aiproposal.dto.ProposalListDTO;
import com.ruben.backend.aiproposal.dto.ProposalRequest;
import com.ruben.backend.aiproposal.service.ProposalService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@Tag("A1")
@ExtendWith(MockitoExtension.class)
class ProposalControllerUnitTest {

  @Mock private ProposalService proposalService;
  @InjectMocks private ProposalController controller;

  @Test
  void returnsTheProposalsOfTheService() {
    ProposalRequest request = new ProposalRequest("We love museums");
    ProposalListDTO proposals =
        new ProposalListDTO(
            List.of(
                new ActivityProposalDTO(
                    "Museum", LocalDate.of(2027, 7, 10), null, null, null, null, null, null)));
    when(proposalService.generate(3L, request)).thenReturn(proposals);

    assertThat(controller.generate(3L, request)).isSameAs(proposals);
  }
}
