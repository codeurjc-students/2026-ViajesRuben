package com.ruben.backend.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.info.Info;
import org.junit.jupiter.api.Test;

class OpenApiConfigUnitTest {

  private final Info info = new OpenApiConfig().openApi().getInfo();

  @Test
  void theApiIsCalledTripMateApi() {
    assertThat(info.getTitle()).isEqualTo("TripMate API");
  }

  @Test
  void theApiHasTheVersionOfTheRelease() {
    assertThat(info.getVersion()).isEqualTo("1.0.0");
  }

  @Test
  void theDescriptionSaysWhatTheApiIsForAndHowToAuthenticate() {
    assertThat(info.getDescription())
        .isEqualTo(
            "REST API of TripMate, a collaborative planner for group trips. All endpoints are under"
                + " /api/v1. Authentication uses a JWT in the HttpOnly cookie AuthToken, set by POST"
                + " /api/v1/auth/login.");
  }
}
