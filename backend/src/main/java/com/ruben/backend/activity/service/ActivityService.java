package com.ruben.backend.activity.service;

import com.ruben.backend.activity.dto.ActivityDTO;
import com.ruben.backend.activity.dto.ActivityRequest;
import com.ruben.backend.activity.dto.DayCostDTO;
import com.ruben.backend.activity.dto.DaySpendingDTO;
import com.ruben.backend.activity.dto.FirstActivityDTO;
import com.ruben.backend.activity.dto.ScheduleChangeRequest;
import com.ruben.backend.activity.dto.TripCostDTO;
import com.ruben.backend.activity.dto.TripSpendingDTO;
import com.ruben.backend.activity.entity.Activity;
import com.ruben.backend.activity.repository.ActivityRepository;
import com.ruben.backend.common.dto.PageDTO;
import com.ruben.backend.common.error.BadRequestException;
import com.ruben.backend.common.error.ForbiddenException;
import com.ruben.backend.common.error.ResourceNotFoundException;
import com.ruben.backend.image.dto.ImageContentDTO;
import com.ruben.backend.image.dto.ImageDTO;
import com.ruben.backend.image.dto.ImageResult;
import com.ruben.backend.image.entity.Image;
import com.ruben.backend.image.service.ImageService;
import com.ruben.backend.trip.entity.Trip;
import com.ruben.backend.trip.service.TripAccessService;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.repository.UserRepository;
import com.ruben.backend.user.service.AuthService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * The activities of a trip. Who may see or change them is decided by the trip, through {@link
 * TripAccessService}: the creator and the participants change any activity of the itinerary (I4);
 * an activity id of another trip is not found.
 */
@Service
public class ActivityService {

  private static final Logger log = LoggerFactory.getLogger(ActivityService.class);

  /** The only properties a client may sort by. */
  private static final Set<String> SORTABLE =
      Set.of("id", "date", "startTime", "name", "cost", "createdAt");

  private final ActivityRepository activityRepository;
  private final UserRepository userRepository;
  private final TripAccessService tripAccessService;
  private final AuthService authService;
  private final ImageService imageService;
  private final ActivityLogService activityLogService;

  public ActivityService(
      ActivityRepository activityRepository,
      UserRepository userRepository,
      TripAccessService tripAccessService,
      AuthService authService,
      ImageService imageService,
      ActivityLogService activityLogService) {
    this.activityRepository = activityRepository;
    this.userRepository = userRepository;
    this.tripAccessService = tripAccessService;
    this.authService = authService;
    this.imageService = imageService;
    this.activityLogService = activityLogService;
  }

  /**
   * One page of the trip's activities, only those of `date` when given.
   *
   * @throws BadRequestException the page asks to sort by a property that is not sortable
   * @throws ResourceNotFoundException no trip has that id
   * @throws ForbiddenException the user may not see the trip
   */
  @Transactional(readOnly = true)
  public PageDTO<ActivityDTO> findPage(Long tripId, LocalDate date, Pageable pageable) {
    checkSortable(pageable);
    tripAccessService.findForRead(tripId);
    return PageDTO.from(
        activityRepository.findByTrip(tripId, date, pageable).map(ActivityDTO::from));
  }

  /**
   * Like {@link #findPage}, for a public (published) trip, which anyone may read. The names of the
   * trip's members are not part of what is public, so no activity says who added it.
   *
   * @throws ResourceNotFoundException no published trip has that id
   */
  @Transactional(readOnly = true)
  public PageDTO<ActivityDTO> findPublicPage(Long tripId, LocalDate date, Pageable pageable) {
    checkSortable(pageable);
    tripAccessService.findPublished(tripId);
    return PageDTO.from(
        activityRepository
            .findByTrip(tripId, date, pageable)
            .map(activity -> ActivityDTO.from(activity).withoutAuthorName()));
  }

  /**
   * Every activity of the trip in time order, not paginated: for the AI reorganization (A2), which
   * needs the whole itinerary.
   *
   * @throws ResourceNotFoundException no trip has that id
   * @throws ForbiddenException the user may not see the trip
   */
  @Transactional(readOnly = true)
  public List<ActivityDTO> findAllInOrder(Long tripId) {
    tripAccessService.findForRead(tripId);
    return activityRepository.findByTripIdOrderByDateAscStartTimeAscIdAsc(tripId).stream()
        .map(ActivityDTO::from)
        .toList();
  }

  /** The first activity of each of the first three days of the trips, in a single query. */
  @Transactional(readOnly = true)
  public List<FirstActivityDTO> findFirstActivities(Collection<Long> tripIds) {
    if (tripIds.isEmpty()) {
      return List.of();
    }
    return activityRepository.findFirstOfFirstDays(tripIds);
  }

  private static void checkSortable(Pageable pageable) {
    pageable
        .getSort()
        .forEach(
            order -> {
              if (!SORTABLE.contains(order.getProperty())) {
                throw new BadRequestException("Cannot sort by '" + order.getProperty() + "'");
              }
            });
  }

  /**
   * The total cost of the trip's activities and what is left of the budget.
   *
   * @throws ResourceNotFoundException no trip has that id
   * @throws ForbiddenException the user may not see the trip
   */
  @Transactional(readOnly = true)
  public TripCostDTO findCost(Long tripId) {
    Trip trip = tripAccessService.findForRead(tripId);
    BigDecimal total = activityRepository.sumCost(tripId);
    if (total == null) {
      total = BigDecimal.ZERO;
    }
    BigDecimal budget = trip.getBudget();
    return new TripCostDTO(total, budget == null ? null : budget.subtract(total));
  }

  /**
   * The data of the spending charts (I5). The sums per category and per day come from the database;
   * here only the days without cost are filled in with 0 and the running sum is added.
   *
   * @throws ResourceNotFoundException no trip has that id
   * @throws ForbiddenException the user may not see the trip
   */
  @Transactional(readOnly = true)
  public TripSpendingDTO findSpending(Long tripId) {
    Trip trip = tripAccessService.findForRead(tripId);
    BigDecimal total = activityRepository.sumCost(tripId);
    return new TripSpendingDTO(
        trip.getBudget(),
        total == null ? BigDecimal.ZERO : total,
        activityRepository.sumCostByCategory(tripId),
        fillDays(trip.getStartDate(), trip.getEndDate(), activityRepository.sumCostByDay(tripId)));
  }

  /**
   * One entry per day from the first to the last day of the trip, 0 where `costs` has no day, with
   * the running sum. A day with cost outside the trip's dates (an activity left behind by a change
   * of dates) widens the range, so the last running sum is the total cost. `costs` is in date
   * order.
   */
  static List<DaySpendingDTO> fillDays(LocalDate start, LocalDate end, List<DayCostDTO> costs) {
    Map<LocalDate, BigDecimal> byDate = new HashMap<>();
    LocalDate first = start;
    LocalDate last = end;
    for (DayCostDTO cost : costs) {
      byDate.put(cost.date(), cost.total());
      if (cost.date().isBefore(first)) {
        first = cost.date();
      }
      if (cost.date().isAfter(last)) {
        last = cost.date();
      }
    }
    List<DaySpendingDTO> days = new ArrayList<>();
    BigDecimal running = BigDecimal.ZERO;
    for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
      BigDecimal spent = byDate.getOrDefault(day, BigDecimal.ZERO);
      running = running.add(spent);
      days.add(new DaySpendingDTO(day, spent, running));
    }
    return days;
  }

  /**
   * The current user becomes the author.
   *
   * @throws BadRequestException the date is outside the trip's dates
   */
  @Transactional
  public ActivityDTO create(Long tripId, ActivityRequest request) {
    Trip trip = tripAccessService.findForItineraryWrite(tripId);
    checkDateInsideTrip(trip, request.date());
    Activity activity =
        new Activity(
            trip,
            userRepository.getReferenceById(authService.getCurrentUser().id()),
            request.name().trim(),
            request.date());
    applyFields(activity, request);
    activity = activityRepository.saveAndFlush(activity);
    activityLogService.recordCreated(trip, activity);
    log.info("Activity {} created in trip {}", activity.getId(), tripId);
    return ActivityDTO.from(activity);
  }

  /**
   * @throws ResourceNotFoundException no such trip, or the activity is not of that trip
   */
  @Transactional(readOnly = true)
  public ActivityDTO findById(Long tripId, Long id) {
    tripAccessService.findForRead(tripId);
    return ActivityDTO.from(findActivity(tripId, id));
  }

  /**
   * Replaces every editable field; the picture is not touched. The change log gets one line, with
   * the names of the fields that really changed.
   */
  @Transactional
  public ActivityDTO update(Long tripId, Long id, ActivityRequest request) {
    Trip trip = tripAccessService.findForItineraryWrite(tripId);
    Activity activity = findActivity(tripId, id);
    checkDateInsideTrip(trip, request.date());
    List<String> changedFields = ActivityFieldChanges.between(activity, request);
    activity.setName(request.name().trim());
    activity.setDate(request.date());
    applyFields(activity, request);
    activity = activityRepository.saveAndFlush(activity);
    activityLogService.recordUpdated(trip, activity, changedFields);
    log.info("Activity {} of trip {} updated", id, tripId);
    return ActivityDTO.from(activity);
  }

  /**
   * Changes the date and times of several activities of the trip, all of them or none (A2). Only
   * the creator. Every change is checked before any is made; one that changes nothing is skipped,
   * and each of the others is logged as an edit.
   *
   * @return the activities of the changes, in the same order
   * @throws ResourceNotFoundException no such trip, or one of the activities is not of it
   * @throws ForbiddenException the user is not the creator of the trip
   * @throws BadRequestException an activity appears twice, or a date is outside the trip's dates
   */
  @Transactional
  public List<ActivityDTO> reschedule(Long tripId, List<ScheduleChangeRequest> changes) {
    Trip trip = tripAccessService.findForWrite(tripId);
    if (changes.stream().map(ScheduleChangeRequest::activityId).distinct().count()
        < changes.size()) {
      throw new BadRequestException("An activity appears more than once");
    }
    Map<ScheduleChangeRequest, Activity> activities = new LinkedHashMap<>();
    for (ScheduleChangeRequest change : changes) {
      activities.put(change, findActivity(tripId, change.activityId()));
      checkDateInsideTrip(trip, change.date());
    }
    activities.forEach((change, activity) -> reschedule(trip, activity, change));
    log.info("{} activities of trip {} rescheduled", changes.size(), tripId);
    return activities.values().stream().map(ActivityDTO::from).toList();
  }

  private void reschedule(Trip trip, Activity activity, ScheduleChangeRequest change) {
    List<String> changedFields = ActivityFieldChanges.ofSchedule(activity, change);
    if (changedFields.isEmpty()) {
      return;
    }
    activity.setDate(change.date());
    activity.setStartTime(change.startTime());
    activity.setEndTime(change.endTime());
    activityRepository.saveAndFlush(activity);
    activityLogService.recordUpdated(trip, activity, changedFields);
  }

  /**
   * Deletes the activity and then its picture, in this order because the activity points at it. The
   * log lines of the activity are detached first, for the same reason, and the deletion is logged
   * last, with the activity's name.
   */
  @Transactional
  public void delete(Long tripId, Long id) {
    Trip trip = tripAccessService.findForItineraryWrite(tripId);
    Activity activity = findActivity(tripId, id);
    Image image = activity.getImage();
    String name = activity.getName();
    activityLogService.detachActivity(id);
    activityRepository.delete(activity);
    if (image != null) {
      imageService.delete(image.getId());
    }
    activityLogService.recordDeleted(trip, name);
    log.info("Activity {} of trip {} deleted", id, tripId);
  }

  /**
   * Stores the picture and deletes the previous one, so no image is left behind. Logged as an edit
   * of the `image` field.
   */
  @Transactional
  public ImageResult replaceImage(Long tripId, Long id, MultipartFile file) {
    Trip trip = tripAccessService.findForItineraryWrite(tripId);
    Activity activity = findActivity(tripId, id);
    Image previous = activity.getImage();
    Image image = imageService.save(file);
    activity.setImage(image);
    activityRepository.save(activity);
    if (previous != null) {
      imageService.delete(previous.getId());
    }
    activityLogService.recordUpdated(trip, activity, List.of(ActivityFieldChanges.IMAGE));
    log.info("Activity {} {} its image", id, previous == null ? "got" : "replaced");
    return new ImageResult(ImageDTO.from(image), previous == null);
  }

  /**
   * Removes the picture, logged as an edit of the `image` field; doing it when there is none
   * changes nothing and logs nothing.
   */
  @Transactional
  public void deleteImage(Long tripId, Long id) {
    Trip trip = tripAccessService.findForItineraryWrite(tripId);
    Activity activity = findActivity(tripId, id);
    Image image = activity.getImage();
    if (image == null) {
      return;
    }
    activity.setImage(null);
    activityRepository.save(activity);
    imageService.delete(image.getId());
    activityLogService.recordUpdated(trip, activity, List.of(ActivityFieldChanges.IMAGE));
    log.info("Activity {} lost its image", id);
  }

  /**
   * @throws ResourceNotFoundException no such trip or activity, or the activity has no picture
   */
  @Transactional(readOnly = true)
  public ImageContentDTO findImageContent(Long tripId, Long id) {
    tripAccessService.findForRead(tripId);
    Image image = findActivity(tripId, id).getImage();
    if (image == null) {
      throw new ResourceNotFoundException("The activity has no image");
    }
    return imageService.findContent(image.getId());
  }

  /**
   * Deletes every activity of a trip and their pictures. For the trip's own deletion: the caller
   * has already checked that the user may delete the trip.
   */
  @Transactional
  public void deleteAllByTrip(Long tripId) {
    List<UUID> imageIds = activityRepository.findImageIdsByTripId(tripId);
    activityRepository.deleteByTripId(tripId);
    imageService.deleteAll(imageIds);
  }

  /**
   * Copies every activity of a trip into another trip (I9), with the current user as author and
   * each date moved by `dayOffset` days; a picture is duplicated as a new image, never shared. The
   * caller has already authorised both trips.
   */
  @Transactional
  public void copyAll(Long sourceTripId, Trip target, long dayOffset) {
    User author = userRepository.getReferenceById(authService.getCurrentUser().id());
    List<Activity> copies =
        activityRepository.findByTripIdOrderByDateAscStartTimeAscIdAsc(sourceTripId).stream()
            .map(source -> copyOf(source, target, author, dayOffset))
            .toList();
    activityRepository.saveAll(copies);
    log.info(
        "{} activities copied from trip {} to trip {}",
        copies.size(),
        sourceTripId,
        target.getId());
  }

  private Activity copyOf(Activity source, Trip target, User author, long dayOffset) {
    Activity copy =
        new Activity(target, author, source.getName(), source.getDate().plusDays(dayOffset));
    copy.setDescription(source.getDescription());
    copy.setLocation(source.getLocation());
    copy.setStartTime(source.getStartTime());
    copy.setEndTime(source.getEndTime());
    copy.setCost(source.getCost());
    copy.setCategory(source.getCategory());
    if (source.getImage() != null) {
      copy.setImage(imageService.copy(source.getImage().getId()));
    }
    return copy;
  }

  private Activity findActivity(Long tripId, Long id) {
    return activityRepository
        .findByIdAndTripId(id, tripId)
        .orElseThrow(() -> new ResourceNotFoundException("Activity not found"));
  }

  private static void checkDateInsideTrip(Trip trip, LocalDate date) {
    if (date.isBefore(trip.getStartDate()) || date.isAfter(trip.getEndDate())) {
      throw new BadRequestException("The date is outside the trip's dates");
    }
  }

  private static void applyFields(Activity activity, ActivityRequest request) {
    activity.setStartTime(request.startTime());
    activity.setEndTime(request.endTime());
    activity.setCost(request.cost());
    activity.setCategory(request.category());
    activity.setLocation(ActivityFieldChanges.blankToNull(request.location()));
    activity.setDescription(ActivityFieldChanges.blankToNull(request.description()));
  }
}
