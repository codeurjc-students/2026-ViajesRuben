package com.ruben.backend.ai.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Key and model of the AI provider (`app.ai.*`). Without a key the fake provider is used. */
@Validated
@ConfigurationProperties("app.ai")
public record AiProperties(String apiKey, @NotBlank String model) {

  /** Leaves the key out, so that it cannot end up in a log. */
  @Override
  public String toString() {
    return "AiProperties[model=" + model + "]";
  }
}
