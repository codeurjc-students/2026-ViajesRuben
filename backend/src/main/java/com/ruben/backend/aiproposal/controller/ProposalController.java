package com.ruben.backend.aiproposal.controller;

import com.ruben.backend.aiproposal.dto.ProposalListDTO;
import com.ruben.backend.aiproposal.dto.ProposalRequest;
import com.ruben.backend.aiproposal.service.ProposalService;
import com.ruben.backend.common.error.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/ai-proposals")
public class ProposalController {

  private final ProposalService proposalService;

  public ProposalController(ProposalService proposalService) {
    this.proposalService = proposalService;
  }

  @Operation(
      summary = "Generate activity proposals with AI",
      description =
          "The trip's creator or a participant (not the administrator). The AI proposes"
              + " activities for the trip's destination and dates, its budget if it has one, and"
              + " the group's preferences. The answer is 200 and not 201 because nothing is"
              + " created: the proposals are not saved and nothing is added to the itinerary."
              + " Each proposal has the fields of an activity, and its date is inside the trip. It"
              + " can take several seconds.")
  @ApiResponse(responseCode = "200", description = "At least one valid proposal")
  @ApiResponse(
      responseCode = "400",
      description = "Missing or blank preferences, or more than 1000 characters",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "401",
      description = "Not logged in",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description =
          "Only the trip's creator and its participants may do it (the administrator and anyone"
              + " else may not)",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = "No trip has that id",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "429",
      description = "The usage limit of the AI service is reached",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "503",
      description = "The AI service failed, or none of its proposals is valid",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @PostMapping
  public ProposalListDTO generate(
      @PathVariable Long tripId, @Valid @RequestBody ProposalRequest request) {
    return proposalService.generate(tripId, request);
  }
}
