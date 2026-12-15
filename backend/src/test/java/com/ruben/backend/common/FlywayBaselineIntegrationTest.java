package com.ruben.backend.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.DatabaseCleaner;
import com.ruben.backend.trip.entity.Trip;
import com.ruben.backend.trip.repository.TripRepository;
import com.ruben.backend.user.repository.UserRepository;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Upgrade from release 0.2: the application starts on a database that already has the 0.2 tables
 * and rows but no Flyway history. It has its own container, prepared before Spring starts.
 */
@SpringBootTest
class FlywayBaselineIntegrationTest {

  @ServiceConnection
  static final MySQLContainer MYSQL = new MySQLContainer(DockerImageName.parse("mysql:26.10.0.1"));

  static {
    MYSQL.start();
    createDatabaseOfRelease02();
  }

  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private UserRepository userRepository;
  @Autowired private TripRepository tripRepository;
  @Autowired private DatabaseCleaner databaseCleaner;

  @AfterEach
  void tearDown() {
    databaseCleaner.clear();
  }

  @Test
  void aDatabaseWithoutHistoryIsBaselinedAtVersionOneAndKeepsItsRows() {
    // Version 1 is only a BASELINE row: V1 was not executed, which would have made it of type SQL.
    // The later migrations are executed on top of it.
    assertThat(
            jdbcTemplate.queryForList(
                "select concat(version, ' ', type) from flyway_schema_history"
                    + " order by installed_rank",
                String.class))
        .containsExactly("1 BASELINE", "2 SQL", "3 SQL", "4 SQL");

    var user = userRepository.findByEmail("existing@tripmate.com").orElseThrow();
    assertThat(user.getName()).isEqualTo("Existing User");
    assertThat(tripRepository.findByCreatorId(user.getId(), PageRequest.of(0, 10)))
        .extracting(Trip::getName)
        .containsExactly("Existing trip");
  }

  /** The V1 script run by hand gives the 0.2 tables without any trace of Flyway. */
  private static void createDatabaseOfRelease02() {
    try (Connection connection =
            DriverManager.getConnection(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
        Statement statement = connection.createStatement()) {
      ScriptUtils.executeSqlScript(
          connection, new ClassPathResource("db/migration/V1__baseline.sql"));
      statement.executeUpdate(
          "insert into users (id, email, name, password, registration_date, role, status)"
              + " values (1, 'existing@tripmate.com', 'Existing User', 'not-used', '2026-11-01',"
              + " 'USER', 'ACTIVE')");
      statement.executeUpdate(
          "insert into trip (name, destination, start_date, end_date, created_at, creator_id)"
              + " values ('Existing trip', 'Rome', '2026-12-01', '2026-12-05',"
              + " '2026-11-01 10:00:00', 1)");
    } catch (SQLException e) {
      throw new IllegalStateException("The 0.2 database could not be prepared", e);
    }
  }
}
