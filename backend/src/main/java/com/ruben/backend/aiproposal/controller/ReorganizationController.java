package com.ruben.backend.aiproposal.controller;

import com.ruben.backend.aiproposal.dto.ReorganizationDTO;
import com.ruben.backend.aiproposal.service.ReorganizationService;
import com.ruben.backend.common.error.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/ai-reorganization")
public class ReorganizationController {

  private final ReorganizationService reorganizationService;

  public ReorganizationController(ReorganizationService reorganizationService) {
    this.reorganizationService = reorganizationService;
  }

  @Operation(
      summary = "Propose a reorganization of the itinerary with AI",
      description =
          "The trip's creator only. The AI proposes new dates and times for existing activities,"
              + " taking the detected conflicts into account; it never adds, removes or renames an"
              + " activity, nor changes its cost. The answer is 200 and not 201 because nothing is"
              + " created or changed: the proposal is not saved. Each change has the current and"
              + " the proposed date and times, and the list is empty when no change is proposed. It"
              + " can take several seconds.")
  @ApiResponse(responseCode = "200", description = "The proposed changes, possibly none")
  @ApiResponse(
      responseCode = "401",
      description = "Not logged in",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description = "Only the trip's creator may do it",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = "No trip has that id",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "409",
      description = "The trip has no activities",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "429",
      description = "The usage limit of the AI service is reached",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "503",
      description = "The AI service failed, or its answer is not valid",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @PostMapping
  public ReorganizationDTO propose(@PathVariable Long tripId) {
    return reorganizationService.propose(tripId);
  }
}
