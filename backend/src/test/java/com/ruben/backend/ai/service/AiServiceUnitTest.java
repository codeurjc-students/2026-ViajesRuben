package com.ruben.backend.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ruben.backend.ai.client.AiClient;
import com.ruben.backend.ai.entity.AiRequest;
import com.ruben.backend.ai.entity.AiRequestResult;
import com.ruben.backend.ai.entity.AiRequestType;
import com.ruben.backend.ai.repository.AiRequestRepository;
import com.ruben.backend.common.error.AiQuotaExceededException;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@Tag("A1")
@Tag("A2")
@ExtendWith(MockitoExtension.class)
class AiServiceUnitTest {

  @Mock private AiClient aiClient;
  @Mock private AiRequestRepository requestRepository;

  private AiService service;

  @BeforeEach
  void setUp() {
    service = new AiService(aiClient, requestRepository);
    lenient().when(aiClient.model()).thenReturn("test-model");
  }

  @Test
  @Tag("I6")
  void countRequestsCountsEveryStoredRequest() {
    when(requestRepository.count()).thenReturn(4L);

    assertThat(service.countRequests()).isEqualTo(4L);
  }

  @Test
  void returnsTheAnswerAndRecordsASuccess() {
    when(aiClient.generate(AiRequestType.GENERATE, "You plan trips", "Three days in Rome", true))
        .thenReturn("{}");
    Instant before = Instant.now().minusSeconds(1);

    String answer =
        service.generate(7L, AiRequestType.GENERATE, "You plan trips", "Three days in Rome", true);

    assertThat(answer).isEqualTo("{}");
    AiRequest saved = savedRequest();
    assertThat(saved.getUserId()).isEqualTo(7L);
    assertThat(saved.getType()).isEqualTo(AiRequestType.GENERATE);
    assertThat(saved.getModel()).isEqualTo("test-model");
    assertThat(saved.getResult()).isEqualTo(AiRequestResult.SUCCESS);
    assertThat(saved.getCreatedAt()).isBetween(before, Instant.now());
    assertThat(saved.getId()).isNull();
  }

  @Test
  void recordsAFailureAndRethrowsIt() {
    AiQuotaExceededException failure = new AiQuotaExceededException("Limit reached");
    when(aiClient.generate(
            AiRequestType.REORGANIZE, "You reorganize trips", "Move the museum", false))
        .thenThrow(failure);

    assertThatThrownBy(
            () ->
                service.generate(
                    7L, AiRequestType.REORGANIZE, "You reorganize trips", "Move the museum", false))
        .isSameAs(failure);

    AiRequest saved = savedRequest();
    assertThat(saved.getType()).isEqualTo(AiRequestType.REORGANIZE);
    assertThat(saved.getResult()).isEqualTo(AiRequestResult.ERROR);
  }

  /** Fails unless exactly one request was saved. */
  private AiRequest savedRequest() {
    ArgumentCaptor<AiRequest> captor = ArgumentCaptor.forClass(AiRequest.class);
    verify(requestRepository).save(captor.capture());
    return captor.getValue();
  }
}
