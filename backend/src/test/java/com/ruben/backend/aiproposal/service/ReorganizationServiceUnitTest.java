package com.ruben.backend.aiproposal.service;

import static com.ruben.backend.aiproposal.service.ReorganizationTestData.END;
import static com.ruben.backend.aiproposal.service.ReorganizationTestData.START;
import static com.ruben.backend.aiproposal.service.ReorganizationTestData.activity;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ruben.backend.activity.dto.ActivityDTO;
import com.ruben.backend.activity.dto.TripConflictsDTO;
import com.ruben.backend.activity.service.ActivityService;
import com.ruben.backend.activity.service.ConflictService;
import com.ruben.backend.ai.entity.AiRequestType;
import com.ruben.backend.ai.service.AiService;
import com.ruben.backend.aiproposal.dto.ScheduleChangeDTO;
import com.ruben.backend.common.error.AiUnavailableException;
import com.ruben.backend.common.error.ConflictException;
import com.ruben.backend.common.error.ForbiddenException;
import com.ruben.backend.trip.entity.Trip;
import com.ruben.backend.trip.service.TripAccessService;
import com.ruben.backend.user.UserTestData;
import com.ruben.backend.user.dto.UserDTO;
import com.ruben.backend.user.entity.Role;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.entity.UserStatus;
import com.ruben.backend.user.service.AuthService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@Tag("A2")
@ExtendWith(MockitoExtension.class)
class ReorganizationServiceUnitTest {

  private static final ActivityDTO MUSEUM = activity(1, "Museum", START, "10:00", "12:00");
  private static final TripConflictsDTO CONFLICTS =
      new TripConflictsDTO(List.of(), List.of(), null);
  private static final ScheduleChangeDTO CHANGE =
      new ScheduleChangeDTO(1L, "Museum", START, null, null, END, null, null);

  @Mock private TripAccessService tripAccessService;
  @Mock private AuthService authService;
  @Mock private ActivityService activityService;
  @Mock private ConflictService conflictService;
  @Mock private AiService aiService;
  @Mock private ReorganizationPromptBuilder promptBuilder;
  @Mock private ReorganizationParser parser;
  @InjectMocks private ReorganizationService service;

  private void tripWith(List<ActivityDTO> activities) {
    User ana = UserTestData.user(7L, "ana@example.com", Role.USER, UserStatus.ACTIVE);
    when(tripAccessService.findForWrite(1L)).thenReturn(new Trip(ana, "Rome", "Rome", START, END));
    when(authService.getCurrentUser()).thenReturn(UserDTO.from(ana));
    when(activityService.findAllInOrder(1L)).thenReturn(activities);
  }

  private void aiAnswers(Optional<List<ScheduleChangeDTO>> parsed) {
    tripWith(List.of(MUSEUM));
    when(conflictService.findConflicts(1L)).thenReturn(CONFLICTS);
    when(promptBuilder.systemInstruction()).thenReturn("system");
    when(promptBuilder.userPrompt(START, END, List.of(MUSEUM), CONFLICTS)).thenReturn("prompt");
    when(aiService.generate(7L, AiRequestType.REORGANIZE, "system", "prompt", true))
        .thenReturn("answer");
    when(parser.parse("answer", START, END, Map.of(1L, MUSEUM))).thenReturn(parsed);
  }

  @Test
  void asksForAReorganizationWithTheActivitiesAndTheirConflicts() {
    aiAnswers(Optional.of(List.of(CHANGE)));

    assertThat(service.propose(1L).changes()).containsExactly(CHANGE);
  }

  @Test
  void noProposedChangeIsAnEmptyList() {
    aiAnswers(Optional.of(List.of()));

    assertThat(service.propose(1L).changes()).isEmpty();
  }

  @Test
  void anAnswerThatCannotBeReadIsAnUnavailableService() {
    aiAnswers(Optional.empty());

    assertThatThrownBy(() -> service.propose(1L)).isInstanceOf(AiUnavailableException.class);
  }

  @Test
  void aTripWithoutActivitiesIsAConflictAndTheAiIsNotAsked() {
    tripWith(List.of());

    assertThatThrownBy(() -> service.propose(1L))
        .isInstanceOf(ConflictException.class)
        .hasMessage("The trip has no activities to reorganize");

    verifyNoInteractions(aiService, conflictService, parser);
  }

  @Test
  void whenTheUserIsNotTheCreatorNothingElseHappens() {
    ForbiddenException refused = new ForbiddenException("No");
    when(tripAccessService.findForWrite(1L)).thenThrow(refused);

    assertThatThrownBy(() -> service.propose(1L)).isSameAs(refused);

    verifyNoInteractions(activityService, conflictService, aiService);
  }

  @Test
  void anAiFailureIsNotHidden() {
    tripWith(List.of(MUSEUM));
    when(conflictService.findConflicts(1L)).thenReturn(CONFLICTS);
    AiUnavailableException failure = new AiUnavailableException("Down");
    when(aiService.generate(anyLong(), any(), any(), any(), anyBoolean())).thenThrow(failure);

    assertThatThrownBy(() -> service.propose(1L)).isSameAs(failure);

    verifyNoInteractions(parser);
  }
}
