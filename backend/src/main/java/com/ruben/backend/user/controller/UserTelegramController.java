package com.ruben.backend.user.controller;

import com.ruben.backend.common.error.ErrorResponse;
import com.ruben.backend.user.dto.TelegramLinkDTO;
import com.ruben.backend.user.dto.TelegramStatusDTO;
import com.ruben.backend.user.service.TelegramLinkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The Telegram connection of one's own account (A3). */
@RestController
@RequestMapping("/api/v1/users/{id}/telegram")
public class UserTelegramController {

  private static final String NOT_LOGGED_IN = "Not logged in";
  private static final String NOT_ALLOWED = "It is another user's profile, or the administrator's";
  private static final String NO_USER = "No user has that id";

  private final TelegramLinkService telegramLinkService;

  public UserTelegramController(TelegramLinkService telegramLinkService) {
    this.telegramLinkService = telegramLinkService;
  }

  @Operation(
      summary = "Get one's own Telegram connection",
      description =
          "`available` is false when the application has no Telegram bot; `connected` says whether"
              + " the account is linked. The administrator has no Telegram connection.")
  @ApiResponse(responseCode = "200", description = "The status")
  @ApiResponse(
      responseCode = "401",
      description = NOT_LOGGED_IN,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description = NOT_ALLOWED,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = NO_USER,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @GetMapping
  public TelegramStatusDTO getStatus(@PathVariable Long id) {
    return telegramLinkService.getStatus(id);
  }

  @Operation(
      summary = "Create a one-time link to connect Telegram",
      description =
          "The `t.me` link opens the bot with a code that is valid once, for 15 minutes. A new link"
              + " replaces the previous one. The account is connected when the user presses Start in"
              + " Telegram.")
  @ApiResponse(responseCode = "200", description = "The link and when it expires")
  @ApiResponse(
      responseCode = "401",
      description = NOT_LOGGED_IN,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description = NOT_ALLOWED,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = NO_USER,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "503",
      description = "Telegram is not available",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @PostMapping("/link")
  public TelegramLinkDTO createLink(@PathVariable Long id) {
    return telegramLinkService.createLink(id);
  }

  @Operation(
      summary = "Disconnect Telegram",
      description = "Also drops any pending link. Answers 204 also when it was not connected.")
  @ApiResponse(responseCode = "204", description = "The account has no Telegram connection now")
  @ApiResponse(
      responseCode = "401",
      description = NOT_LOGGED_IN,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description = NOT_ALLOWED,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = NO_USER,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @DeleteMapping
  public ResponseEntity<Void> disconnect(@PathVariable Long id) {
    telegramLinkService.disconnect(id);
    return ResponseEntity.noContent().build();
  }
}
