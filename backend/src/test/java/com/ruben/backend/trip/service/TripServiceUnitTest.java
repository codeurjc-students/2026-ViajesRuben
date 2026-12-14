package com.ruben.backend.trip.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ruben.backend.activity.service.ActivityLogService;
import com.ruben.backend.activity.service.ActivityService;
import com.ruben.backend.common.dto.PageDTO;
import com.ruben.backend.common.error.BadRequestException;
import com.ruben.backend.common.error.ForbiddenException;
import com.ruben.backend.common.error.ResourceNotFoundException;
import com.ruben.backend.image.ImageTestData;
import com.ruben.backend.image.dto.ImageContentDTO;
import com.ruben.backend.image.dto.ImageResult;
import com.ruben.backend.image.entity.Image;
import com.ruben.backend.image.service.ImageService;
import com.ruben.backend.invitation.service.InvitationService;
import com.ruben.backend.notification.event.TripDatesChangedEvent;
import com.ruben.backend.participation.service.ParticipationService;
import com.ruben.backend.trip.dto.AdminTripDTO;
import com.ruben.backend.trip.dto.TripDTO;
import com.ruben.backend.trip.dto.TripRequest;
import com.ruben.backend.trip.entity.Trip;
import com.ruben.backend.trip.repository.TripRepository;
import com.ruben.backend.user.UserTestData;
import com.ruben.backend.user.dto.UserDTO;
import com.ruben.backend.user.entity.Role;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.entity.UserStatus;
import com.ruben.backend.user.repository.UserRepository;
import com.ruben.backend.user.service.AuthService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

@Tag("B4")
@ExtendWith(MockitoExtension.class)
class TripServiceUnitTest {

  private static final MockMultipartFile PICTURE =
      new MockMultipartFile("file", "a.png", "image/png", ImageTestData.png(100));
  private static final TripRequest REQUEST =
      new TripRequest(
          "  Lisbon trip ",
          " Lisbon ",
          LocalDate.of(2027, 5, 1),
          LocalDate.of(2027, 5, 5),
          new BigDecimal("1200.50"),
          "  Pastéis de nata  ");

  @Mock private TripRepository tripRepository;
  @Mock private UserRepository userRepository;
  @Mock private AuthService authService;
  @Mock private ImageService imageService;
  @Mock private TripAccessService tripAccessService;
  @Mock private ActivityService activityService;
  @Mock private InvitationService invitationService;
  @Mock private ParticipationService participationService;
  @Mock private ActivityLogService activityLogService;
  @Mock private ApplicationEventPublisher eventPublisher;

  private TripService tripService;
  private User ana;
  private User bob;

  @BeforeEach
  void setUp() {
    tripService =
        new TripService(
            tripRepository,
            userRepository,
            authService,
            imageService,
            tripAccessService,
            activityService,
            invitationService,
            participationService,
            activityLogService,
            eventPublisher);
    ana = UserTestData.user(7L, "ana@example.com", Role.USER, UserStatus.ACTIVE);
    bob = UserTestData.user(8L, "bob@example.com", Role.USER, UserStatus.ACTIVE);
  }

  /** Ana is the logged-in user. */
  private void anaIsLoggedIn() {
    when(authService.getCurrentUser()).thenReturn(UserDTO.from(ana));
  }

  private static Trip newTrip(User creator, Long id) {
    Trip trip =
        new Trip(creator, "Trip", "Rome", LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17));
    ReflectionTestUtils.setField(trip, "id", id);
    return trip;
  }

  /**
   * A trip of the given creator, as {@link TripAccessService} would answer: the trip for Ana, who
   * is the logged-in user, a refusal for anyone else. The rule itself is tested in
   * `TripAccessServiceUnitTest`.
   */
  private Trip tripOf(User creator, Long id) {
    Trip trip = newTrip(creator, id);
    if (creator == ana) {
      lenient().when(tripAccessService.findForRead(id)).thenReturn(trip);
      lenient().when(tripAccessService.findForWrite(id)).thenReturn(trip);
      lenient().when(tripAccessService.findForDelete(id)).thenReturn(trip);
      lenient().when(tripAccessService.findForUnpublish(id)).thenReturn(trip);
    } else {
      ForbiddenException refusal = new ForbiddenException("Only the creator can access this trip");
      lenient().when(tripAccessService.findForRead(id)).thenThrow(refusal);
      lenient().when(tripAccessService.findForWrite(id)).thenThrow(refusal);
      lenient().when(tripAccessService.findForDelete(id)).thenThrow(refusal);
      lenient().when(tripAccessService.findForUnpublish(id)).thenThrow(refusal);
    }
    return trip;
  }

  private static Image image() {
    Image image = new Image(ImageTestData.png(10), "image/png");
    ReflectionTestUtils.setField(image, "id", UUID.randomUUID());
    return image;
  }

  // --- publication (I7) ---

  @Test
  @Tag("I7")
  void changePublicationPublishesTheTripAndSetsTheDate() {
    anaIsLoggedIn();
    Trip trip = tripOf(ana, 5L);
    when(tripRepository.saveAndFlush(trip)).thenReturn(trip);

    when(participationService.countByTrip(5L)).thenReturn(1L);

    TripDTO published = tripService.changePublication(5L, true);

    assertThat(published.participantCount()).isEqualTo(1);
    assertThat(published.published()).isTrue();
    assertThat(published.publishedAt()).isNotNull();
    assertThat(trip.isPublished()).isTrue();
  }

  @Test
  @Tag("I7")
  void publishingAPublishedTripAgainKeepsItsFirstDate() {
    anaIsLoggedIn();
    Trip trip = tripOf(ana, 5L);
    when(tripRepository.saveAndFlush(trip)).thenReturn(trip);
    Instant first = tripService.changePublication(5L, true).publishedAt();

    Instant second = tripService.changePublication(5L, true).publishedAt();

    assertThat(second).isEqualTo(first);
  }

  @Test
  @Tag("I7")
  void changePublicationUnpublishesTheTripAndClearsTheDate() {
    anaIsLoggedIn();
    Trip trip = tripOf(ana, 5L);
    trip.publish();
    when(tripRepository.saveAndFlush(trip)).thenReturn(trip);

    TripDTO unpublished = tripService.changePublication(5L, false);

    assertThat(unpublished.published()).isFalse();
    assertThat(unpublished.publishedAt()).isNull();
  }

  @Test
  @Tag("I7")
  void changePublicationOfAnotherUsersTripIsForbiddenAndSavesNothing() {
    tripOf(bob, 6L);

    assertThatThrownBy(() -> tripService.changePublication(6L, true))
        .isInstanceOf(ForbiddenException.class);
    verify(tripRepository, never()).saveAndFlush(any());
  }

  @Test
  @Tag("I7")
  void changePublicationOfAMissingTripIsNotFound() {
    when(tripAccessService.findForWrite(9L)).thenThrow(new ResourceNotFoundException("Trip"));

    assertThatThrownBy(() -> tripService.changePublication(9L, true))
        .isInstanceOf(ResourceNotFoundException.class);
    verify(tripRepository, never()).saveAndFlush(any());
  }

  @Test
  @Tag("I10")
  void theAdministratorUnpublishesAnotherUsersTripThroughTheUnpublishRule() {
    User admin = UserTestData.user(1L, "admin@tripmate.com", Role.ADMIN, UserStatus.ACTIVE);
    when(authService.getCurrentUser()).thenReturn(UserDTO.from(admin));
    Trip trip = newTrip(bob, 6L);
    trip.publish();
    when(tripAccessService.findForUnpublish(6L)).thenReturn(trip);
    when(tripRepository.saveAndFlush(trip)).thenReturn(trip);

    TripDTO result = tripService.changePublication(6L, false);

    assertThat(result.published()).isFalse();
    assertThat(result.creatorId()).isEqualTo(8L);
    verify(tripAccessService, never()).findForWrite(any());
  }

  @Test
  @Tag("I10")
  void publishingStillNeedsTheWriteRuleSoTheAdministratorIsRefused() {
    when(tripAccessService.findForWrite(6L))
        .thenThrow(new ForbiddenException("Only the creator can access this trip"));

    assertThatThrownBy(() -> tripService.changePublication(6L, true))
        .isInstanceOf(ForbiddenException.class);
    verify(tripAccessService, never()).findForUnpublish(any());
    verify(tripRepository, never()).saveAndFlush(any());
  }

  @Test
  @Tag("I10")
  void unpublishingAsAnotherRegularUserIsForbiddenAndSavesNothing() {
    tripOf(bob, 6L);

    assertThatThrownBy(() -> tripService.changePublication(6L, false))
        .isInstanceOf(ForbiddenException.class);
    verify(tripRepository, never()).saveAndFlush(any());
  }

  @Test
  @Tag("I10")
  void unpublishingAMissingTripIsNotFound() {
    when(tripAccessService.findForUnpublish(9L)).thenThrow(new ResourceNotFoundException("Trip"));

    assertThatThrownBy(() -> tripService.changePublication(9L, false))
        .isInstanceOf(ResourceNotFoundException.class);
    verify(tripRepository, never()).saveAndFlush(any());
  }

  // --- list ---

  @Test
  void findPageReturnsTheTripsVisibleToTheCurrentUserKeepingThePosition() {
    anaIsLoggedIn();
    Pageable pageable = PageRequest.of(1, 2, Sort.by("startDate"));
    Trip first = newTrip(ana, 1L);
    Trip second = newTrip(ana, 2L);
    when(tripRepository.findVisibleTo(7L, pageable))
        .thenReturn(new PageImpl<>(List.of(first, second), pageable, 4));
    when(participationService.countByTrips(List.of(1L, 2L))).thenReturn(Map.of(1L, 3L, 2L, 0L));

    PageDTO<TripDTO> page = tripService.findPage(pageable);

    assertThat(page.content()).extracting(TripDTO::id).containsExactly(1L, 2L);
    assertThat(page.content()).extracting(TripDTO::participantCount).containsExactly(3L, 0L);
    assertThat(page.content()).extracting(TripDTO::creatorId).containsOnly(7L);
    assertThat(page.page()).isEqualTo(1);
    assertThat(page.size()).isEqualTo(2);
    assertThat(page.totalElements()).isEqualTo(4);
    assertThat(page.last()).isTrue();
  }

  @Test
  void findPageAcceptsEverySortableProperty() {
    anaIsLoggedIn();
    Pageable pageable =
        PageRequest.of(
            0,
            10,
            Sort.by("id", "name", "destination", "startDate", "endDate", "createdAt").descending());
    when(tripRepository.findVisibleTo(7L, pageable)).thenReturn(new PageImpl<>(List.of()));

    assertThat(tripService.findPage(pageable).content()).isEmpty();
  }

  @Test
  void findPageRejectsSortingByANestedOrUnknownProperty() {
    Pageable nested = PageRequest.of(0, 10, Sort.by("creator.password"));

    assertThatThrownBy(() -> tripService.findPage(nested))
        .isInstanceOf(BadRequestException.class)
        .hasMessage("Cannot sort by 'creator.password'");
    verifyNoInteractions(tripRepository);
  }

  // --- date changes (A6) ---

  private void updateDates(LocalDate start, LocalDate end) {
    Trip trip = tripOf(ana, 5L);
    when(tripRepository.saveAndFlush(trip)).thenReturn(trip);
    tripService.update(5L, new TripRequest("New name", "Porto", start, end, null, null));
  }

  private TripDatesChangedEvent datesChanged(LocalDate newStart, LocalDate newEnd) {
    return new TripDatesChangedEvent(
        5L, ana.getName(), LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17), newStart, newEnd);
  }

  @Test
  @Tag("A6")
  void changingTheStartDateAnnouncesTheOldAndNewDates() {
    anaIsLoggedIn();

    updateDates(LocalDate.of(2027, 7, 9), LocalDate.of(2027, 7, 17));

    verify(eventPublisher)
        .publishEvent(datesChanged(LocalDate.of(2027, 7, 9), LocalDate.of(2027, 7, 17)));
  }

  @Test
  @Tag("A6")
  void changingTheEndDateAnnouncesTheOldAndNewDates() {
    anaIsLoggedIn();

    updateDates(LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 20));

    verify(eventPublisher)
        .publishEvent(datesChanged(LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 20)));
  }

  @Test
  @Tag("A6")
  void changingOnlyOtherFieldsAnnouncesNothing() {
    updateDates(LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17));

    verifyNoInteractions(eventPublisher);
  }

  // --- create ---

  @Test
  void createStoresTheTripForTheCurrentUserWithTrimmedText() {
    anaIsLoggedIn();
    when(userRepository.getReferenceById(7L)).thenReturn(ana);
    when(tripRepository.saveAndFlush(any(Trip.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    TripDTO created = tripService.create(REQUEST);

    assertThat(created.participantCount()).isZero();

    assertThat(created.creatorId()).isEqualTo(7L);
    assertThat(created.name()).isEqualTo("Lisbon trip");
    assertThat(created.destination()).isEqualTo("Lisbon");
    assertThat(created.startDate()).isEqualTo(LocalDate.of(2027, 5, 1));
    assertThat(created.endDate()).isEqualTo(LocalDate.of(2027, 5, 5));
    assertThat(created.budget()).isEqualByComparingTo("1200.50");
    assertThat(created.description()).isEqualTo("Pastéis de nata");
    assertThat(created.coverImageId()).isNull();
  }

  @Test
  void createKeepsTheOptionalFieldsEmptyWhenTheyAreMissingOrBlank() {
    anaIsLoggedIn();
    when(userRepository.getReferenceById(7L)).thenReturn(ana);
    when(tripRepository.saveAndFlush(any(Trip.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    TripDTO created =
        tripService.create(
            new TripRequest(
                "Trip", "Rome", LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 10), null, "   "));

    assertThat(created.budget()).isNull();
    assertThat(created.description()).isNull();
  }

  // --- read ---

  @Test
  void findByIdReturnsTheTripToItsCreator() {
    tripOf(ana, 1L);

    when(participationService.countByTrip(1L)).thenReturn(2L);

    TripDTO trip = tripService.findById(1L);

    assertThat(trip.name()).isEqualTo("Trip");
    assertThat(trip.destination()).isEqualTo("Rome");
    assertThat(trip.participantCount()).isEqualTo(2);
  }

  @Test
  void updateReplacesEveryEditableFieldAndKeepsTheCover() {
    anaIsLoggedIn();
    Trip trip = tripOf(ana, 1L);
    Image cover = image();
    trip.setCoverImage(cover);
    trip.setBudget(new BigDecimal("5.00"));
    when(tripRepository.saveAndFlush(trip)).thenReturn(trip);
    when(participationService.countByTrip(1L)).thenReturn(3L);

    TripDTO updated = tripService.update(1L, REQUEST);

    assertThat(updated.participantCount()).isEqualTo(3);
    assertThat(updated.name()).isEqualTo("Lisbon trip");
    assertThat(updated.destination()).isEqualTo("Lisbon");
    assertThat(updated.startDate()).isEqualTo(LocalDate.of(2027, 5, 1));
    assertThat(updated.endDate()).isEqualTo(LocalDate.of(2027, 5, 5));
    assertThat(updated.budget()).isEqualByComparingTo("1200.50");
    assertThat(updated.description()).isEqualTo("Pastéis de nata");
    assertThat(updated.coverImageId()).isEqualTo(cover.getId());
  }

  @Test
  void updateWithNewDatesIsNeverRefusedBecauseOfActivities() {
    anaIsLoggedIn();
    Trip trip = tripOf(ana, 1L);
    when(tripRepository.saveAndFlush(trip)).thenReturn(trip);

    TripDTO updated = tripService.update(1L, REQUEST);

    assertThat(updated.startDate()).isEqualTo(LocalDate.of(2027, 5, 1));
    verifyNoInteractions(activityService);
  }

  @Test
  void updateOfAnotherUsersTripIsForbiddenAndWritesNothing() {
    Trip trip = tripOf(bob, 1L);

    assertThatThrownBy(() -> tripService.update(1L, REQUEST))
        .isInstanceOf(ForbiddenException.class);
    assertThat(trip.getName()).isEqualTo("Trip");
    verify(tripRepository, never()).saveAndFlush(any());
  }

  // --- copy of a public trip (I9) ---

  /** A published trip of Bob, as `findPublished` would answer, with budget and description. */
  private Trip publicTrip(Long id) {
    Trip original = newTrip(bob, id);
    original.setBudget(new BigDecimal("900.00"));
    original.setDescription("Ancient ruins");
    original.publish();
    when(tripAccessService.findPublished(id)).thenReturn(original);
    return original;
  }

  private void copiesAreSavedAsTheyAre() {
    anaIsLoggedIn();
    when(userRepository.getReferenceById(7L)).thenReturn(ana);
    when(tripRepository.saveAndFlush(any(Trip.class))).thenAnswer(call -> call.getArgument(0));
  }

  @Test
  @Tag("I9")
  void copyPublicCreatesAnUnpublishedTripOwnedByTheCallerLinkedToTheOriginal() {
    Trip original = publicTrip(4L);
    copiesAreSavedAsTheyAre();

    TripDTO copy = tripService.copyPublic(4L, null);

    assertThat(copy.creatorId()).isEqualTo(7L);
    assertThat(copy.name()).isEqualTo("Trip");
    assertThat(copy.destination()).isEqualTo("Rome");
    assertThat(copy.budget()).isEqualByComparingTo("900.00");
    assertThat(copy.description()).isEqualTo("Ancient ruins");
    assertThat(copy.published()).isFalse();
    assertThat(copy.publishedAt()).isNull();
    ArgumentCaptor<Trip> saved = ArgumentCaptor.forClass(Trip.class);
    verify(tripRepository).saveAndFlush(saved.capture());
    assertThat(saved.getValue()).isNotSameAs(original);
    assertThat(saved.getValue().getCopiedFrom()).isSameAs(original);
  }

  @Test
  @Tag("I9")
  void copyPublicWithoutADateKeepsTheOriginalDatesAndCopiesTheActivitiesUnmoved() {
    publicTrip(4L);
    copiesAreSavedAsTheyAre();

    TripDTO copy = tripService.copyPublic(4L, null);

    assertThat(copy.startDate()).isEqualTo(LocalDate.of(2027, 7, 10));
    assertThat(copy.endDate()).isEqualTo(LocalDate.of(2027, 7, 17));
    ArgumentCaptor<Trip> saved = ArgumentCaptor.forClass(Trip.class);
    verify(tripRepository).saveAndFlush(saved.capture());
    verify(activityService).copyAll(4L, saved.getValue(), 0L);
  }

  @Test
  @Tag("I9")
  void copyPublicWithAStartDateKeepsTheLengthAndMovesTheActivitiesByTheSameDays() {
    publicTrip(4L);
    copiesAreSavedAsTheyAre();

    TripDTO copy = tripService.copyPublic(4L, LocalDate.of(2027, 8, 1));

    assertThat(copy.startDate()).isEqualTo(LocalDate.of(2027, 8, 1));
    assertThat(copy.endDate()).isEqualTo(LocalDate.of(2027, 8, 8));
    ArgumentCaptor<Trip> saved = ArgumentCaptor.forClass(Trip.class);
    verify(tripRepository).saveAndFlush(saved.capture());
    verify(activityService).copyAll(4L, saved.getValue(), 22L);
  }

  @Test
  @Tag("I9")
  void copyPublicWithAnEarlierStartDateMovesEverythingBack() {
    publicTrip(4L);
    copiesAreSavedAsTheyAre();

    TripDTO copy = tripService.copyPublic(4L, LocalDate.of(2027, 7, 1));

    assertThat(copy.startDate()).isEqualTo(LocalDate.of(2027, 7, 1));
    assertThat(copy.endDate()).isEqualTo(LocalDate.of(2027, 7, 8));
    verify(activityService).copyAll(eq(4L), any(Trip.class), eq(-9L));
  }

  @Test
  @Tag("I9")
  void copyPublicDuplicatesTheCoverAsANewImage() {
    Trip original = publicTrip(4L);
    Image cover = image();
    Image duplicate = image();
    original.setCoverImage(cover);
    when(imageService.copy(cover.getId())).thenReturn(duplicate);
    copiesAreSavedAsTheyAre();

    TripDTO copy = tripService.copyPublic(4L, null);

    assertThat(copy.coverImageId()).isEqualTo(duplicate.getId()).isNotEqualTo(cover.getId());
  }

  @Test
  @Tag("I9")
  void copyPublicOfATripWithoutCoverDoesNotTouchImages() {
    publicTrip(4L);
    copiesAreSavedAsTheyAre();

    TripDTO copy = tripService.copyPublic(4L, null);

    assertThat(copy.coverImageId()).isNull();
    verifyNoInteractions(imageService);
  }

  @Test
  @Tag("I9")
  void copyPublicOfAnUnpublishedOrUnknownTripIsNotFoundAndCopiesNothing() {
    when(tripAccessService.findPublished(4L))
        .thenThrow(new ResourceNotFoundException("Trip not found"));

    assertThatThrownBy(() -> tripService.copyPublic(4L, null))
        .isInstanceOf(ResourceNotFoundException.class);
    verify(tripRepository, never()).saveAndFlush(any());
    verifyNoInteractions(activityService, imageService);
  }

  @Test
  @Tag("I1")
  @Tag("I2")
  void deleteRemovesTheParticipationsAndInvitationsBeforeTheActivitiesAndTheTrip() {
    anaIsLoggedIn();
    Trip trip = tripOf(ana, 1L);

    tripService.delete(1L);

    InOrder order =
        Mockito.inOrder(participationService, invitationService, activityService, tripRepository);
    order.verify(participationService).deleteAllByTrip(1L);
    order.verify(invitationService).deleteAllByTrip(1L);
    order.verify(activityService).deleteAllByTrip(1L);
    order.verify(tripRepository).delete(trip);
  }

  @Test
  @Tag("I4")
  void deleteRemovesTheChangeLogAfterTheInvitationsAndBeforeTheActivities() {
    anaIsLoggedIn();
    Trip trip = tripOf(ana, 1L);

    tripService.delete(1L);

    InOrder order =
        Mockito.inOrder(invitationService, activityLogService, activityService, tripRepository);
    order.verify(invitationService).deleteAllByTrip(1L);
    order.verify(activityLogService).deleteAllByTrip(1L);
    order.verify(activityService).deleteAllByTrip(1L);
    order.verify(tripRepository).delete(trip);
  }

  @Test
  @Tag("I9")
  void deleteMakesTheCopiesIndependentAfterTheActivitiesAndBeforeTheTrip() {
    anaIsLoggedIn();
    Trip trip = tripOf(ana, 1L);

    tripService.delete(1L);

    InOrder order = Mockito.inOrder(activityService, tripRepository);
    order.verify(activityService).deleteAllByTrip(1L);
    order.verify(tripRepository).clearCopiedFrom(1L);
    order.verify(tripRepository).delete(trip);
  }

  @Test
  void deleteRemovesTheTripAndThenItsCoverImage() {
    anaIsLoggedIn();
    Trip trip = tripOf(ana, 1L);
    Image cover = image();
    trip.setCoverImage(cover);

    tripService.delete(1L);

    InOrder order = Mockito.inOrder(activityService, tripRepository, imageService);
    order.verify(activityService).deleteAllByTrip(1L);
    order.verify(tripRepository).delete(trip);
    order.verify(imageService).delete(cover.getId());
  }

  @Test
  void deleteRemovesTheActivitiesBeforeTheTripEvenWithoutCover() {
    anaIsLoggedIn();
    Trip trip = tripOf(ana, 1L);

    tripService.delete(1L);

    InOrder order = Mockito.inOrder(activityService, tripRepository);
    order.verify(activityService).deleteAllByTrip(1L);
    order.verify(tripRepository).delete(trip);
  }

  @Test
  void deleteOfATripWithoutCoverDoesNotTouchImages() {
    anaIsLoggedIn();
    Trip trip = tripOf(ana, 1L);

    tripService.delete(1L);

    verify(tripRepository).delete(trip);
    verifyNoInteractions(imageService);
  }

  @Test
  void deleteOfAnotherUsersTripIsForbiddenAndDeletesNothing() {
    Trip trip = tripOf(bob, 1L);
    trip.setCoverImage(image());

    assertThatThrownBy(() -> tripService.delete(1L)).isInstanceOf(ForbiddenException.class);
    verify(tripRepository, never()).delete(any());
    verifyNoInteractions(imageService, activityService, invitationService, participationService);
  }

  @Test
  @Tag("B8")
  void theAdministratorDeletesAnotherUsersTripWithItsActivitiesAndCover() {
    User admin = UserTestData.user(1L, "admin@tripmate.com", Role.ADMIN, UserStatus.ACTIVE);
    when(authService.getCurrentUser()).thenReturn(UserDTO.from(admin));
    Trip trip = newTrip(bob, 1L);
    Image cover = image();
    trip.setCoverImage(cover);
    when(tripAccessService.findForDelete(1L)).thenReturn(trip);

    tripService.delete(1L);

    InOrder order = Mockito.inOrder(activityService, tripRepository, imageService);
    order.verify(activityService).deleteAllByTrip(1L);
    order.verify(tripRepository).delete(trip);
    order.verify(imageService).delete(cover.getId());
    verify(tripAccessService, never()).findForWrite(any());
  }

  @Test
  @Tag("B8")
  void findAllPageSearchesEveryTripWithTheTrimmedText() {
    Pageable pageable = PageRequest.of(0, 10, Sort.by("createdAt"));
    Trip first = newTrip(ana, 1L);
    Trip second = newTrip(bob, 2L);
    when(tripRepository.searchAll("rome", pageable))
        .thenReturn(new PageImpl<>(List.of(first, second), pageable, 2));

    PageDTO<AdminTripDTO> page = tripService.findAllPage("  rome ", pageable);

    assertThat(page.content()).extracting(AdminTripDTO::id).containsExactly(1L, 2L);
    assertThat(page.content())
        .extracting(AdminTripDTO::creatorEmail)
        .containsExactly("ana@example.com", "bob@example.com");
    assertThat(page.last()).isTrue();
  }

  @Test
  @Tag("B8")
  void findAllPageTreatsBlankOrMissingSearchAsEverything() {
    Pageable pageable = PageRequest.of(0, 10);
    when(tripRepository.searchAll(null, pageable)).thenReturn(new PageImpl<>(List.of()));

    assertThat(tripService.findAllPage("   ", pageable).content()).isEmpty();
    assertThat(tripService.findAllPage(null, pageable).content()).isEmpty();
    verify(tripRepository, times(2)).searchAll(null, pageable);
  }

  @Test
  @Tag("B8")
  void findAllPageRejectsASortThatIsNotWhitelisted() {
    Pageable pageable = PageRequest.of(0, 10, Sort.by("creator.password"));

    assertThatThrownBy(() -> tripService.findAllPage(null, pageable))
        .isInstanceOf(BadRequestException.class)
        .hasMessage("Cannot sort by 'creator.password'");
    verifyNoInteractions(tripRepository);
  }

  @Test
  void theFirstCoverIsStoredAndReportedAsCreated() {
    Trip trip = tripOf(ana, 1L);
    Image stored = image();
    when(imageService.save(PICTURE)).thenReturn(stored);

    ImageResult result = tripService.replaceCover(1L, PICTURE);

    assertThat(result.created()).isTrue();
    assertThat(result.image().id()).isEqualTo(stored.getId());
    assertThat(trip.getCoverImage()).isSameAs(stored);
    verify(tripRepository).save(trip);
    verify(imageService, never()).delete(any());
  }

  @Test
  void replacingTheCoverDeletesThePreviousImage() {
    Trip trip = tripOf(ana, 1L);
    Image previous = image();
    trip.setCoverImage(previous);
    Image stored = image();
    when(imageService.save(PICTURE)).thenReturn(stored);

    ImageResult result = tripService.replaceCover(1L, PICTURE);

    assertThat(result.created()).isFalse();
    assertThat(trip.getCoverImage()).isSameAs(stored);
    verify(imageService).delete(previous.getId());
  }

  @Test
  void replacingTheCoverOfAnotherUsersTripIsForbiddenAndStoresNothing() {
    tripOf(bob, 1L);

    assertThatThrownBy(() -> tripService.replaceCover(1L, PICTURE))
        .isInstanceOf(ForbiddenException.class);
    verifyNoInteractions(imageService);
  }

  @Test
  void aRejectedImageLeavesTheCoverUntouched() {
    Trip trip = tripOf(ana, 1L);
    when(imageService.save(PICTURE)).thenThrow(new BadRequestException("The image is empty"));

    assertThatThrownBy(() -> tripService.replaceCover(1L, PICTURE))
        .isInstanceOf(BadRequestException.class);
    assertThat(trip.getCoverImage()).isNull();
    verify(tripRepository, never()).save(any());
  }

  @Test
  void deleteCoverUnlinksAndDeletesTheImage() {
    Trip trip = tripOf(ana, 1L);
    Image cover = image();
    trip.setCoverImage(cover);

    tripService.deleteCover(1L);

    assertThat(trip.getCoverImage()).isNull();
    verify(tripRepository).save(trip);
    verify(imageService).delete(cover.getId());
  }

  @Test
  void deleteCoverWithoutCoverChangesNothing() {
    tripOf(ana, 1L);

    tripService.deleteCover(1L);

    verify(tripRepository, never()).save(any());
    verifyNoInteractions(imageService);
  }

  @Test
  void deleteCoverOfAnotherUsersTripIsForbidden() {
    tripOf(bob, 1L);

    assertThatThrownBy(() -> tripService.deleteCover(1L)).isInstanceOf(ForbiddenException.class);
  }

  @Test
  void theCreatorCanReadTheCoverBytes() {
    Trip trip = tripOf(ana, 1L);
    Image cover = image();
    trip.setCoverImage(cover);
    ImageContentDTO content = new ImageContentDTO(cover.getData(), "image/png");
    when(imageService.findContent(cover.getId())).thenReturn(content);

    assertThat(tripService.findCoverContent(1L)).isEqualTo(content);
  }

  @Test
  void readingTheCoverOfATripWithoutOneIsNotFound() {
    tripOf(ana, 1L);

    assertThatThrownBy(() -> tripService.findCoverContent(1L))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("The trip has no cover");
  }

  @Test
  void readingTheCoverOfAnotherUsersTripIsForbidden() {
    tripOf(bob, 1L);

    assertThatThrownBy(() -> tripService.findCoverContent(1L))
        .isInstanceOf(ForbiddenException.class);
  }
}
