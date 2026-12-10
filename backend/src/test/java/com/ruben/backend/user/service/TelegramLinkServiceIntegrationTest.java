package com.ruben.backend.user.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.common.security.TripMateUserDetails;
import com.ruben.backend.common.security.TripMateUserDetailsService;
import com.ruben.backend.user.StubTelegramBot;
import com.ruben.backend.user.dto.RegisterRequest;
import com.ruben.backend.user.dto.TelegramLinkDTO;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.repository.UserRepository;
import java.time.Instant;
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

/** The start-up of this context already runs V3 and lets Hibernate validate the schema. */
@Tag("A3")
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Import({TestcontainersConfiguration.class, StubTelegramBot.Config.class})
class TelegramLinkServiceIntegrationTest {

  @Autowired private DatabaseCleaner databaseCleaner;
  @Autowired private TelegramLinkService linkService;
  @Autowired private UserService userService;
  @Autowired private UserRepository userRepository;
  @Autowired private TripMateUserDetailsService userDetailsService;
  @Autowired private JdbcTemplate jdbcTemplate;

  private long anaId;

  @BeforeEach
  void setUp() {
    databaseCleaner.clear();
    anaId = registerAndLogIn("Ana", "ana@example.com");
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  private long registerAndLogIn(String name, String email) {
    long id = userService.register(new RegisterRequest(name, email, "secret-pass")).id();
    TripMateUserDetails details = userDetailsService.loadUserById(id);
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                details, null, details.getAuthorities()));
    return id;
  }

  private User ana() {
    return userRepository.findById(anaId).orElseThrow();
  }

  private static String codeOf(TelegramLinkDTO link) {
    return link.url().substring(link.url().indexOf("?start=") + "?start=".length());
  }

  @Test
  void versionThreeAddsTheColumnsWithTheirUniqueKeys() {
    assertThat(
            jdbcTemplate.queryForObject(
                "select success from flyway_schema_history where version = '3'", Boolean.class))
        .isTrue();
    assertThat(
            jdbcTemplate.queryForList(
                "select column_name from information_schema.statistics"
                    + " where table_schema = database() and table_name = 'users'"
                    + " and non_unique = 0 and column_name like 'telegram%'",
                String.class))
        .containsExactlyInAnyOrder("telegram_user_id", "telegram_link_token");
  }

  @Test
  void theCodeOfTheLinkConnectsTheAccountAndIsCleared() {
    String code = codeOf(linkService.createLink(anaId));

    assertThat(linkService.link(code, 555L)).isEqualTo(LinkResult.CONNECTED);

    assertThat(ana().getTelegramUserId()).isEqualTo(555L);
    assertThat(ana().getTelegramLinkToken()).isNull();
    assertThat(ana().getTelegramLinkExpiresAt()).isNull();
    assertThat(linkService.link(code, 555L)).isEqualTo(LinkResult.INVALID);
    assertThat(linkService.getStatus(anaId).connected()).isTrue();
  }

  @Test
  void anExpiredCodeDoesNothing() {
    String code = codeOf(linkService.createLink(anaId));
    User ana = ana();
    ana.setTelegramLinkExpiresAt(Instant.now().minusSeconds(1));
    userRepository.save(ana);

    assertThat(linkService.link(code, 555L)).isEqualTo(LinkResult.INVALID);
    assertThat(ana().getTelegramUserId()).isNull();
  }

  @Test
  void aTelegramAccountStaysWithItsFirstUser() {
    assertThat(linkService.link(codeOf(linkService.createLink(anaId)), 555L))
        .isEqualTo(LinkResult.CONNECTED);
    long bobId = registerAndLogIn("Bob", "bob@example.com");

    assertThat(linkService.link(codeOf(linkService.createLink(bobId)), 555L))
        .isEqualTo(LinkResult.ALREADY_LINKED);
    assertThat(ana().getTelegramUserId()).isEqualTo(555L);
  }

  @Test
  void disconnectingForgetsTheTelegramAccountAndThePendingCode() {
    linkService.link(codeOf(linkService.createLink(anaId)), 555L);
    String pending = codeOf(linkService.createLink(anaId));

    linkService.disconnect(anaId);

    assertThat(ana().getTelegramUserId()).isNull();
    assertThat(linkService.link(pending, 555L)).isEqualTo(LinkResult.INVALID);
  }
}
