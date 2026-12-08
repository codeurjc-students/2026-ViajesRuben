package com.ruben.backend.aiproposal.service;

import com.ruben.backend.activity.dto.ActivityDTO;
import com.ruben.backend.activity.dto.TripConflictsDTO;
import com.ruben.backend.activity.service.ActivityService;
import com.ruben.backend.activity.service.ConflictService;
import com.ruben.backend.ai.entity.AiRequestType;
import com.ruben.backend.ai.service.AiService;
import com.ruben.backend.aiproposal.dto.ReorganizationDTO;
import com.ruben.backend.aiproposal.dto.ScheduleChangeDTO;
import com.ruben.backend.common.error.AiQuotaExceededException;
import com.ruben.backend.common.error.AiUnavailableException;
import com.ruben.backend.common.error.ConflictException;
import com.ruben.backend.common.error.ForbiddenException;
import com.ruben.backend.common.error.ResourceNotFoundException;
import com.ruben.backend.trip.entity.Trip;
import com.ruben.backend.trip.service.TripAccessService;
import com.ruben.backend.user.service.AuthService;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * A2: asks the AI to reorganize the itinerary of a trip. Nothing is saved: the changes are only
 * returned, and the creator applies them in a later step.
 */
@Service
public class ReorganizationService {

  private static final Logger log = LoggerFactory.getLogger(ReorganizationService.class);

  private final TripAccessService tripAccessService;
  private final AuthService authService;
  private final ActivityService activityService;
  private final ConflictService conflictService;
  private final AiService aiService;
  private final ReorganizationPromptBuilder promptBuilder;
  private final ReorganizationParser parser;

  public ReorganizationService(
      TripAccessService tripAccessService,
      AuthService authService,
      ActivityService activityService,
      ConflictService conflictService,
      AiService aiService,
      ReorganizationPromptBuilder promptBuilder,
      ReorganizationParser parser) {
    this.tripAccessService = tripAccessService;
    this.authService = authService;
    this.activityService = activityService;
    this.conflictService = conflictService;
    this.aiService = aiService;
    this.promptBuilder = promptBuilder;
    this.parser = parser;
  }

  /**
   * The creator of the trip asks for a reorganization. This method is deliberately not
   * transactional: each read is its own short transaction, and the answer of the AI is awaited with
   * no transaction and no connection held.
   *
   * @throws ResourceNotFoundException no trip has that id
   * @throws ForbiddenException the user is not the creator of the trip
   * @throws ConflictException the trip has no activities
   * @throws AiQuotaExceededException the usage limit of the AI is reached
   * @throws AiUnavailableException the AI failed, or its answer is not the expected JSON
   */
  public ReorganizationDTO propose(Long tripId) {
    Trip trip = tripAccessService.findForWrite(tripId);
    long userId = authService.getCurrentUser().id();
    List<ActivityDTO> activities = activityService.findAllInOrder(tripId);
    if (activities.isEmpty()) {
      throw new ConflictException("The trip has no activities to reorganize");
    }
    TripConflictsDTO conflicts = conflictService.findConflicts(tripId);
    String answer =
        aiService.generate(
            userId,
            AiRequestType.REORGANIZE,
            promptBuilder.systemInstruction(),
            promptBuilder.userPrompt(trip.getStartDate(), trip.getEndDate(), activities, conflicts),
            true);
    Map<Long, ActivityDTO> byId =
        activities.stream().collect(Collectors.toMap(ActivityDTO::id, Function.identity()));
    List<ScheduleChangeDTO> changes =
        parser
            .parse(answer, trip.getStartDate(), trip.getEndDate(), byId)
            .orElseThrow(
                () ->
                    new AiUnavailableException(
                        "The AI service did not return a valid reorganization."));
    log.info("User {} got {} AI changes for trip {}", userId, changes.size(), tripId);
    return new ReorganizationDTO(changes);
  }
}
