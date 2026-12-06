package com.ruben.backend.aiproposal.service;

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
import com.ruben.backend.user.service.AuthService;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * A1: asks the AI for activities for a trip. Nothing is saved: the proposals are only returned, and
 * accepting them is a later step.
 */
@Service
public class ProposalService {

  private static final Logger log = LoggerFactory.getLogger(ProposalService.class);

  private final TripAccessService tripAccessService;
  private final AuthService authService;
  private final AiService aiService;
  private final ProposalPromptBuilder promptBuilder;
  private final ProposalParser parser;

  public ProposalService(
      TripAccessService tripAccessService,
      AuthService authService,
      AiService aiService,
      ProposalPromptBuilder promptBuilder,
      ProposalParser parser) {
    this.tripAccessService = tripAccessService;
    this.authService = authService;
    this.aiService = aiService;
    this.promptBuilder = promptBuilder;
    this.parser = parser;
  }

  /**
   * The creator or a participant of the trip asks for proposals. This method is deliberately not
   * transactional: reading the trip is its own short transaction, and the answer of the AI, which
   * can take many seconds, is awaited with no transaction and no connection held.
   *
   * @throws ResourceNotFoundException no trip has that id
   * @throws ForbiddenException the user may not change the trip's itinerary
   * @throws AiQuotaExceededException the usage limit of the AI is reached
   * @throws AiUnavailableException the AI failed, or none of its proposals is valid
   */
  public ProposalListDTO generate(Long tripId, ProposalRequest request) {
    Trip trip = tripAccessService.findForItineraryWrite(tripId);
    long userId = authService.getCurrentUser().id();
    String answer =
        aiService.generate(
            userId,
            AiRequestType.GENERATE,
            promptBuilder.systemInstruction(),
            promptBuilder.userPrompt(
                trip.getDestination(),
                trip.getStartDate(),
                trip.getEndDate(),
                trip.getBudget(),
                request.preferences()),
            true);
    List<ActivityProposalDTO> proposals =
        parser.parse(answer, trip.getStartDate(), trip.getEndDate());
    if (proposals.isEmpty()) {
      log.warn("The AI gave no valid proposal for trip {}", tripId);
      throw new AiUnavailableException("The AI service did not return any valid proposal.");
    }
    log.info("User {} got {} AI proposals for trip {}", userId, proposals.size(), tripId);
    return new ProposalListDTO(proposals);
  }
}
