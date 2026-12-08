package com.ruben.backend.activity.controller;

import com.ruben.backend.activity.dto.ActivityDTO;
import com.ruben.backend.activity.dto.ActivityRequest;
import com.ruben.backend.activity.dto.ReorganizationRequest;
import com.ruben.backend.activity.dto.TripCostDTO;
import com.ruben.backend.activity.dto.TripSpendingDTO;
import com.ruben.backend.activity.service.ActivityService;
import com.ruben.backend.common.dto.PageDTO;
import com.ruben.backend.common.error.ErrorResponse;
import com.ruben.backend.image.dto.ImageContentDTO;
import com.ruben.backend.image.dto.ImageDTO;
import com.ruben.backend.image.dto.ImageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/activities")
public class ActivityController {

  private static final String NOT_LOGGED_IN = "Not logged in";
  private static final String CANNOT_SEE =
      "The user may not see the trip (only its creator, its participants and the administrator"
          + " may)";
  private static final String NOT_ALLOWED =
      "Only the trip's creator and its participants may do it (the administrator and anyone else"
          + " may not)";
  private static final String NO_ACTIVITY = "No trip has that id, or it has no such activity";

  private final ActivityService activityService;

  public ActivityController(ActivityService activityService) {
    this.activityService = activityService;
  }

  private static String activityUrl(Long tripId, Long id) {
    return "/api/v1/trips/" + tripId + "/activities/" + id;
  }

  @Operation(
      summary = "List a trip's activities",
      description =
          "The trip's creator, a participant, or the administrator (read only). Paginated: `?page=0&size=10` (50 at most), sorted by date and"
              + " start time by default; activities without a start time come first on their"
              + " day. `date=yyyy-MM-dd` keeps only the activities of that day. `sort` accepts"
              + " `id`, `date`, `startTime`, `name`, `cost` and `createdAt`. Each activity says"
              + " who added it (`authorId`, `authorName`).")
  @ApiResponse(responseCode = "200", description = "One page of activities")
  @ApiResponse(
      responseCode = "400",
      description = "Invalid trip id, date, page, size or sort parameter",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "401",
      description = NOT_LOGGED_IN,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description = CANNOT_SEE,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = "No trip has that id",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @GetMapping
  public PageDTO<ActivityDTO> getActivities(
      @PathVariable Long tripId,
      @Parameter(description = "Only the activities of this day, `yyyy-MM-dd`")
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate date,
      @ParameterObject
          @PageableDefault(
              size = 10,
              sort = {"date", "startTime", "id"})
          Pageable pageable) {
    return activityService.findPage(tripId, date, pageable);
  }

  @Operation(
      summary = "Get what a trip's activities cost",
      description =
          "The trip's creator, a participant, or the administrator (read only). `totalCost` is the sum of the costs of all the activities (0"
              + " without any cost) and `remainingBudget` is the trip's budget minus that total,"
              + " negative when the activities cost more and null when the trip has no budget.")
  @ApiResponse(responseCode = "200", description = "The total cost and the remaining budget")
  @ApiResponse(
      responseCode = "400",
      description = "The trip id is not a number",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "401",
      description = NOT_LOGGED_IN,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description = CANNOT_SEE,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = "No trip has that id",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @GetMapping("/cost")
  public TripCostDTO getCost(@PathVariable Long tripId) {
    return activityService.findCost(tripId);
  }

  @Operation(
      summary = "Get the data of a trip's spending charts",
      description =
          "The trip's creator, a participant, or the administrator (read only). `budget` is the"
              + " trip's budget (null without one) and `totalCost` the sum of all the costs (0"
              + " without any). `byCategory` is the cost per category, the biggest first, only"
              + " for the categories with some cost; the activities without category are one"
              + " entry with a null `category`. `byDay` has every day of the trip with what was"
              + " spent that day (`total`, 0 when nothing) and the sum up to that day"
              + " (`cumulative`); a day outside the trip's dates with cost is included too, so the"
              + " last `cumulative` is `totalCost`. Activities without cost are ignored. The sums"
              + " are computed in the database.")
  @ApiResponse(responseCode = "200", description = "The spending per category and per day")
  @ApiResponse(
      responseCode = "400",
      description = "The trip id is not a number",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "401",
      description = NOT_LOGGED_IN,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description = CANNOT_SEE,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = "No trip has that id",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @GetMapping("/spending")
  public TripSpendingDTO getSpending(@PathVariable Long tripId) {
    return activityService.findSpending(tripId);
  }

  @Operation(
      summary = "Create an activity",
      description =
          "The trip's creator or a participant, who becomes the author. `date` must be within the"
              + " trip's dates; times are `HH:mm`, the end strictly after the start and not without"
              + " a start. The picture is set afterwards with `PUT .../{activityId}/image`. The"
              + " `Location` header is the URL of the new activity. The change is recorded in the"
              + " trip's change log (`GET /api/v1/trips/{tripId}/activity-log`), as are the"
              + " following ones.")
  @ApiResponse(responseCode = "201", description = "The activity was created")
  @ApiResponse(
      responseCode = "400",
      description = "Missing or invalid fields, or the date is outside the trip's dates",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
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
      description = "No trip has that id",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @PostMapping
  public ResponseEntity<ActivityDTO> createActivity(
      @PathVariable Long tripId, @Valid @RequestBody ActivityRequest request) {
    ActivityDTO activity = activityService.create(tripId, request);
    return ResponseEntity.created(URI.create(activityUrl(tripId, activity.id()))).body(activity);
  }

  @Operation(
      summary = "Get an activity by id",
      description =
          "The trip's creator, a participant, or the administrator (read only). `imageId` is null without picture; otherwise the picture is at"
              + " `GET /api/v1/images/{imageId}`.")
  @ApiResponse(responseCode = "200", description = "The activity")
  @ApiResponse(
      responseCode = "400",
      description = "An id is not a number",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "401",
      description = NOT_LOGGED_IN,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description = CANNOT_SEE,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = NO_ACTIVITY,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @GetMapping("/{activityId}")
  public ActivityDTO getActivity(@PathVariable Long tripId, @PathVariable Long activityId) {
    return activityService.findById(tripId, activityId);
  }

  @Operation(
      summary = "Replace an activity's details",
      description =
          "The trip's creator or a participant, whoever added the activity. Every field is"
              + " replaced; the picture is not changed. The log line lists the fields that"
              + " really changed.")
  @ApiResponse(responseCode = "200", description = "The updated activity")
  @ApiResponse(
      responseCode = "400",
      description = "Missing or invalid fields, or the date is outside the trip's dates",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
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
      description = NO_ACTIVITY,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @PutMapping("/{activityId}")
  public ActivityDTO updateActivity(
      @PathVariable Long tripId,
      @PathVariable Long activityId,
      @Valid @RequestBody ActivityRequest request) {
    return activityService.update(tripId, activityId, request);
  }

  @Operation(
      summary = "Reschedule several activities",
      description =
          "The apply step of the AI reorganization (A2), for the trip's creator only. Changes the"
              + " date and times of the listed activities, all of them or none; their other fields"
              + " and the other activities are not touched. Each activity that really changes gets"
              + " one line in the change log.")
  @ApiResponse(responseCode = "200", description = "The listed activities, as they are now")
  @ApiResponse(
      responseCode = "400",
      description =
          "No changes, invalid fields or times, an activity listed twice, or a date outside the"
              + " trip's dates",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "401",
      description = NOT_LOGGED_IN,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description = "Only the trip's creator may do it",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = "No trip has that id, or one of the activities is not of it",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @PatchMapping
  public List<ActivityDTO> rescheduleActivities(
      @PathVariable Long tripId, @Valid @RequestBody ReorganizationRequest request) {
    return activityService.reschedule(tripId, request.changes());
  }

  @Operation(
      summary = "Delete an activity",
      description =
          "The trip's creator or a participant, whoever added the activity. The picture is"
              + " deleted with the activity; the log keeps the line with its name.")
  @ApiResponse(responseCode = "204", description = "The activity was deleted")
  @ApiResponse(
      responseCode = "400",
      description = "An id is not a number",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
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
      description = NO_ACTIVITY,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @DeleteMapping("/{activityId}")
  public ResponseEntity<Void> deleteActivity(
      @PathVariable Long tripId, @PathVariable Long activityId) {
    activityService.delete(tripId, activityId);
    return ResponseEntity.noContent().build();
  }

  @Operation(
      summary = "Upload or replace an activity's picture",
      description =
          "The trip's creator or a participant. Multipart form with the picture in the `file`"
              + " part: JPEG, PNG or WebP up to the configured size. The previous picture is"
              + " deleted. Logged as an edit of the `image` field.")
  @ApiResponse(
      responseCode = "201",
      description = "The activity had no picture; `Location` is the picture URL")
  @ApiResponse(responseCode = "200", description = "The previous picture was replaced")
  @ApiResponse(
      responseCode = "400",
      description = "Missing, empty or not a JPEG, PNG or WebP image",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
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
      description = NO_ACTIVITY,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "413",
      description = "The image is too large",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @PutMapping(path = "/{activityId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ImageDTO> replaceActivityImage(
      @PathVariable Long tripId,
      @PathVariable Long activityId,
      @RequestPart("file") MultipartFile file) {
    ImageResult result = activityService.replaceImage(tripId, activityId, file);
    if (result.created()) {
      return ResponseEntity.created(URI.create(activityUrl(tripId, activityId) + "/image"))
          .body(result.image());
    }
    return ResponseEntity.ok(result.image());
  }

  @Operation(
      summary = "Get the bytes of an activity's picture",
      description =
          "The trip's creator, a participant, or the administrator. Not cached, because it changes when the picture is replaced;"
              + " the SPA uses `GET /api/v1/images/{imageId}` instead.")
  @ApiResponse(
      responseCode = "200",
      description = "The picture, with its `Content-Type`",
      content = @Content(mediaType = "image/*"))
  @ApiResponse(
      responseCode = "400",
      description = "An id is not a number",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "401",
      description = NOT_LOGGED_IN,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description = CANNOT_SEE,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = "No such trip or activity, or the activity has no picture",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @GetMapping("/{activityId}/image")
  public ResponseEntity<byte[]> getActivityImage(
      @PathVariable Long tripId, @PathVariable Long activityId) {
    ImageContentDTO image = activityService.findImageContent(tripId, activityId);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(image.contentType()))
        .contentLength(image.data().length)
        .cacheControl(CacheControl.noCache())
        .body(image.data());
  }

  @Operation(
      summary = "Delete an activity's picture",
      description =
          "The trip's creator or a participant. Also answers 204 when there was no picture, and"
              + " then logs nothing; otherwise it is logged as an edit of the `image` field.")
  @ApiResponse(responseCode = "204", description = "The activity has no picture now")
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
      description = NO_ACTIVITY,
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @DeleteMapping("/{activityId}/image")
  public ResponseEntity<Void> deleteActivityImage(
      @PathVariable Long tripId, @PathVariable Long activityId) {
    activityService.deleteImage(tripId, activityId);
    return ResponseEntity.noContent().build();
  }
}
