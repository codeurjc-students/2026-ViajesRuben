package com.ruben.backend.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.TestcontainersConfiguration;
import com.ruben.backend.ai.entity.AiRequestType;
import com.ruben.backend.user.entity.Role;
import com.ruben.backend.user.entity.User;
import com.ruben.backend.user.repository.UserRepository;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@Tag("A1")
@Tag("A2")
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AiServiceIntegrationTest {

  @Autowired private AiService aiService;
  @Autowired private UserRepository userRepository;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private DatabaseCleaner databaseCleaner;

  @BeforeEach
  void setUp() {
    databaseCleaner.clear();
  }

  /** Other tests that share the database delete the users directly. */
  @AfterEach
  void tearDown() {
    databaseCleaner.clear();
  }

  @Test
  void aRequestIsSavedInTheTableOfTheV2Migration() {
    User user =
        userRepository.save(new User("Test User", "ai@test.tripmate.com", "not-used", Role.USER));

    String answer =
        aiService.generate(
            user.getId(), AiRequestType.GENERATE, "You plan trips", "Three days in Rome", true);

    assertThat(answer).contains("\"proposals\"");
    assertThat(
            jdbcTemplate.queryForObject(
                "select success from flyway_schema_history where version = '2'", Boolean.class))
        .isTrue();
    Map<String, Object> row = jdbcTemplate.queryForMap("select * from ai_request");
    // These are all the columns: there is nowhere to keep the key or the prompt.
    assertThat(row)
        .containsOnlyKeys("id", "user_id", "type", "model", "result", "created_at")
        .containsEntry("user_id", user.getId())
        .containsEntry("type", "GENERATE")
        .containsEntry("model", "fake")
        .containsEntry("result", "SUCCESS");
    assertThat(row.get("created_at")).isNotNull();
  }
}
