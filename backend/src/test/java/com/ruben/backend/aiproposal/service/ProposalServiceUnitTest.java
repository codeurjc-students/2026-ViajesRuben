package com.ruben.backend.aiproposal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ruben.backend.ai.entity.AiRequestType;
import com.ruben.backend.ai.service.AiService;
import com.ruben.backend.aiproposal.dto.ActivityProposalDTO;
import com.ruben.backend.aiproposal.dto.ProposalListDTO;
import com.ruben.backend.aiproposal.dto.ProposalRequest;
import com.ruben.backend.common.error.AiQuotaExceededException;
import com.ruben.backend.common.error.AiUnavailableException;
import com.ruben.backend.common.error.ForbiddenException;
import com.ruben.backend.common.error.ResourceNotFoundException;
import com.ruben.backend.trip.entity.Trip;
import com.ruben.backend.trip.service.TripAccessService;
import com.ruben.backend.user.UserTestData;
import com.ruben.backend.user.dto.UserDTO;
import com.ruben.backend.user.entity.Role;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.entity.UserStatus;
import com.ruben.backend.user.service.AuthService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@Tag("A1")
@ExtendWith(MockitoExtension.class)
class ProposalServiceUnitTest {

  private static final LocalDate START = LocalDate.of(2027, 7, 10);
  private static final LocalDate END = LocalDate.of(2027, 7, 14);
  private static final ProposalRequest REQUEST = new ProposalRequest("We love museums");
  private static final ActivityProposalDTO PROPOSAL =
      new ActivityProposalDTO("Museum", START, null, null, null, null, null, null);

  @Mock private TripAccessService tripAccessService;
  @Mock private AuthService authService;
  @Mock private AiService aiService;
  @Mock private ProposalPromptBuilder promptBuilder;
  @Mock private ProposalParser parser;

  private ProposalService service;
  private Trip trip;

  @BeforeEach
  void setUp() {
    service = new ProposalService(tripAccessService, authService, aiService, promptBuilder, parser);
    User ana = UserTestData.user(7L, "ana@example.com", Role.USER, UserStatus.ACTIVE);
    trip = new Trip(ana, "Rome", "Rome", START, END);
    trip.setBudget(new BigDecimal("800.00"));
  }

  private void accessAllowed() {
    when(tripAccessService.findForItineraryWrite(1L)).thenReturn(trip);
    when(authService.getCurrentUser())
        .thenReturn(
            UserDTO.from(UserTestData.user(7L, "ana@example.com", Role.USER, UserStatus.ACTIVE)));
  }

  @Test
  void asksTheAiForAGenerationInJsonModeWithTheTripAndThePreferences() {
    accessAllowed();
    when(promptBuilder.systemInstruction()).thenReturn("system");
    when(promptBuilder.userPrompt("Rome", START, END, new BigDecimal("800.00"), "We love museums"))
        .thenReturn("user prompt");
    when(aiService.generate(7L, AiRequestType.GENERATE, "system", "user prompt", true))
        .thenReturn("the answer");
    when(parser.parse("the answer", START, END)).thenReturn(List.of(PROPOSAL));

    ProposalListDTO result = service.generate(1L, REQUEST);

    assertThat(result.proposals()).containsExactly(PROPOSAL);
  }

  @Test
  void aTripWithoutBudgetSendsNoBudget() {
    trip.setBudget(null);
    accessAllowed();
    when(aiService.generate(anyLong(), any(), any(), any(), anyBoolean())).thenReturn("answer");
    when(parser.parse("answer", START, END)).thenReturn(List.of(PROPOSAL));

    service.generate(1L, REQUEST);

    verify(promptBuilder).userPrompt("Rome", START, END, null, "We love museums");
  }

  @Test
  void whenTheUserMayNotChangeTheItineraryTheAiIsNotAsked() {
    ForbiddenException refused = new ForbiddenException("No");
    when(tripAccessService.findForItineraryWrite(1L)).thenThrow(refused);

    assertThatThrownBy(() -> service.generate(1L, REQUEST)).isSameAs(refused);

    verifyNoInteractions(aiService, promptBuilder, parser);
  }

  @Test
  void anUnknownTripIsNotFoundAndTheAiIsNotAsked() {
    ResourceNotFoundException missing = new ResourceNotFoundException("Trip not found");
    when(tripAccessService.findForItineraryWrite(1L)).thenThrow(missing);

    assertThatThrownBy(() -> service.generate(1L, REQUEST)).isSameAs(missing);

    verifyNoInteractions(aiService);
  }

  @Test
  void noValidProposalIsAnUnavailableService() {
    accessAllowed();
    when(aiService.generate(anyLong(), any(), any(), any(), anyBoolean())).thenReturn("{}");
    when(parser.parse("{}", START, END)).thenReturn(List.of());

    assertThatThrownBy(() -> service.generate(1L, REQUEST))
        .isInstanceOf(AiUnavailableException.class)
        .hasMessage("The AI service did not return any valid proposal.");
  }

  @Test
  void theQuotaFailureIsNotHidden() {
    accessAllowed();
    AiQuotaExceededException quota = new AiQuotaExceededException("Limit");
    when(aiService.generate(eq(7L), eq(AiRequestType.GENERATE), any(), any(), eq(true)))
        .thenThrow(quota);

    assertThatThrownBy(() -> service.generate(1L, REQUEST)).isSameAs(quota);

    verifyNoInteractions(parser);
  }

  @Test
  void anAiFailureIsNotHidden() {
    accessAllowed();
    AiUnavailableException failure = new AiUnavailableException("Down");
    when(aiService.generate(anyLong(), any(), anyString(), any(), anyBoolean())).thenThrow(failure);
    when(promptBuilder.systemInstruction()).thenReturn("system");

    assertThatThrownBy(() -> service.generate(1L, REQUEST)).isSameAs(failure);
  }
}
