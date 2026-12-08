package com.ruben.backend.aiproposal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.ruben.backend.aiproposal.dto.ReorganizationDTO;
import com.ruben.backend.aiproposal.service.ReorganizationService;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@Tag("A2")
@ExtendWith(MockitoExtension.class)
class ReorganizationControllerUnitTest {

  @Mock private ReorganizationService reorganizationService;
  @InjectMocks private ReorganizationController controller;

  @Test
  void returnsTheReorganizationOfTheService() {
    ReorganizationDTO reorganization = new ReorganizationDTO(List.of());
    when(reorganizationService.propose(3L)).thenReturn(reorganization);

    assertThat(controller.propose(3L)).isSameAs(reorganization);
  }
}
