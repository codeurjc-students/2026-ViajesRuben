package com.ruben.backend.trip.controller;

import com.ruben.backend.common.error.ErrorResponse;
import com.ruben.backend.trip.dto.TripTelegramLinkDTO;
import com.ruben.backend.trip.dto.TripTelegramStatusDTO;
import com.ruben.backend.trip.service.TripTelegramService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The Telegram group of a trip (A4), only for its creator. */
@RestController
@RequestMapping("/api/v1/trips/{id}/telegram")
public class TripTelegramController {

  private static final String NOT_LOGGED_IN = "Not logged in";
  private static final String NOT_CREATOR = "Only the creator of the trip may do this";
  private static final String NO_TRIP = "No trip has that id";

  private final TripTelegramService tripTelegramService;

  public TripTelegramController(TripTelegramService tripTelegramService) {
    this.tripTelegramService = tripTelegramService;
  }

  @Operation(
      summary = "Get the Telegram state of a trip",
      description =
          "`available` is false when the application has no Telegram bot, `creatorConnected` says"
              + " whether the creator has connected Telegram, and `groupLinked` whether the trip has"
              + " a group. The invite link of the group is not returned.")
  @ApiResponse(responseCode = "200", description = "The status")
  @ApiResponse(
      responseCode = "401",
      description = NOT_LOGGED_IN,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description = NOT_CREATOR,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = NO_TRIP,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @GetMapping
  public TripTelegramStatusDTO getStatus(@PathVariable Long id) {
    return tripTelegramService.getStatus(id);
  }

  @Operation(
      summary = "Create a one-time link to create the trip's Telegram group",
      description =
          "The `t.me` link adds the bot, as an administrator that can invite users, to a group that"
              + " the creator picks or creates. Its code is valid once, for 15 minutes, and a new"
              + " link replaces the previous one. The group is linked when the bot receives the code"
              + " from the creator's connected Telegram account.")
  @ApiResponse(responseCode = "200", description = "The link and when it expires")
  @ApiResponse(
      responseCode = "401",
      description = NOT_LOGGED_IN,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description = NOT_CREATOR,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = NO_TRIP,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "409",
      description = "The creator has not connected Telegram, or the trip already has a group",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "503",
      description = "Telegram is not available",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @PostMapping("/link")
  public TripTelegramLinkDTO createGroupLink(@PathVariable Long id) {
    return tripTelegramService.createGroupLink(id);
  }
}
