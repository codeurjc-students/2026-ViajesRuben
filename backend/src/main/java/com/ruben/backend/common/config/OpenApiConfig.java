package com.ruben.backend.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The general information of the OpenAPI document that springdoc generates. */
@Configuration
public class OpenApiConfig {

  @Bean
  OpenAPI openApi() {
    return new OpenAPI()
        .info(
            new Info()
                .title("TripMate API")
                .description(
                    "REST API of TripMate, a collaborative planner for group trips. All endpoints"
                        + " are under /api/v1. Authentication uses a JWT in the HttpOnly cookie"
                        + " AuthToken, set by POST /api/v1/auth/login.")
                .version("1.0.0"));
  }
}
