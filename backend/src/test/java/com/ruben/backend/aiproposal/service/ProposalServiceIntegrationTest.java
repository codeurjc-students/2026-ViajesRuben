package com.ruben.backend.aiproposal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.aiproposal.dto.ActivityProposalDTO;
import com.ruben.backend.aiproposal.dto.ProposalListDTO;
import com.ruben.backend.aiproposal.dto.ProposalRequest;
import com.ruben.backend.common.error.ForbiddenException;
import com.ruben.backend.common.error.ResourceNotFoundException;
import com.ruben.backend.common.security.TripMateUserDetails;
import com.ruben.backend.common.security.TripMateUserDetailsService;
import com.ruben.backend.participation.service.ParticipationService;
import com.ruben.backend.trip.dto.TripDTO;
import com.ruben.backend.trip.dto.TripRequest;
import com.ruben.backend.trip.repository.TripRepository;
import com.ruben.backend.trip.service.TripService;
import com.ruben.backend.user.dto.RegisterRequest;
import com.ruben.backend.user.dto.UserDTO;
import com.ruben.backend.user.repository.UserRepository;
import com.ruben.backend.user.service.UserService;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@Tag("A1")
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ProposalServiceIntegrationTest {

  private static final LocalDate START = LocalDate.of(2027, 7, 10);
  private static final LocalDate END = LocalDate.of(2027, 7, 14);
  private static final ProposalRequest REQUEST = new ProposalRequest("We love museums");

  @Autowired private ProposalService proposalService;
  @Autowired private TripService tripService;
  @Autowired private UserService userService;
  @Autowired private ParticipationService participationService;
  @Autowired private TripRepository tripRepository;
  @Autowired private UserRepository userRepository;
  @Autowired private TripMateUserDetailsService userDetailsService;
  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private JdbcTemplate jdbcTemplate;

  private UserDTO ana;
  private UserDTO bob;
  private UserDTO carla;
  private TripDTO trip;

  @BeforeEach
  void setUp() {
    databaseCleaner.clear();
    ana = userService.register(new RegisterRequest("Ana", "ana@example.com", "secret-pass"));
    bob = userService.register(new RegisterRequest("Bob", "bob@example.com", "secret-pass"));
    carla = userService.register(new RegisterRequest("Carla", "carla@example.com", "secret-pass"));
    logInAs(ana);
    trip = tripService.create(new TripRequest("Rome", "Rome", START, END, null, null));
    participationService.add(
        tripRepository.findById(trip.id()).orElseThrow(),
        userRepository.findById(bob.id()).orElseThrow());
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  private void logInAs(UserDTO user) {
    TripMateUserDetails details = userDetailsService.loadUserById(user.id());
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                details, null, details.getAuthorities()));
  }

  private long recordedRequests() {
    return jdbcTemplate.queryForObject("select count(*) from ai_request", Long.class);
  }

  @Test
  void theCreatorGetsTheProposalsWithDatesInsideTheTripAndTheRequestIsRecorded() {
    ProposalListDTO result = proposalService.generate(trip.id(), REQUEST);

    assertThat(result.proposals())
        .extracting(ActivityProposalDTO::name)
        .containsExactly(
            "Walk through the old town", "Lunch at a local restaurant", "Museum visit");
    assertThat(result.proposals())
        .extracting(ActivityProposalDTO::date)
        .containsExactly(START, START, START.plusDays(1));
    Map<String, Object> row = jdbcTemplate.queryForMap("select * from ai_request");
    assertThat(row)
        .containsEntry("user_id", ana.id())
        .containsEntry("type", "GENERATE")
        .containsEntry("model", "fake")
        .containsEntry("result", "SUCCESS");
  }

  @Test
  void aParticipantGetsTheProposalsAndTheirRequestIsRecordedWithTheirId() {
    logInAs(bob);

    assertThat(proposalService.generate(trip.id(), REQUEST).proposals()).hasSize(3);

    assertThat(jdbcTemplate.queryForObject("select user_id from ai_request", Long.class))
        .isEqualTo(bob.id());
  }

  @Test
  void aOneDayTripKeepsOnlyTheProposalsOfItsOnlyDay() {
    TripDTO oneDay =
        tripService.create(new TripRequest("Day trip", "Rome", START, START, null, null));

    List<ActivityProposalDTO> proposals =
        proposalService.generate(oneDay.id(), REQUEST).proposals();

    assertThat(proposals).hasSize(2).allMatch(proposal -> proposal.date().equals(START));
  }

  @Test
  void aStrangerIsRefusedAndNothingIsRecorded() {
    logInAs(carla);

    assertThatThrownBy(() -> proposalService.generate(trip.id(), REQUEST))
        .isInstanceOf(ForbiddenException.class);

    assertThat(recordedRequests()).isZero();
  }

  @Test
  void anUnknownTripIsNotFoundAndNothingIsRecorded() {
    assertThatThrownBy(() -> proposalService.generate(trip.id() + 1000, REQUEST))
        .isInstanceOf(ResourceNotFoundException.class);

    assertThat(recordedRequests()).isZero();
  }
}
