package com.ruben.backend.ai.config;

import com.ruben.backend.ai.client.AiClient;
import com.ruben.backend.ai.client.FakeAiClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Chooses the AI provider from the configuration. */
@Configuration
public class AiConfig {

  private static final Logger log = LoggerFactory.getLogger(AiConfig.class);

  @Bean
  AiClient aiClient(AiProperties properties) {
    log.info("AI provider: fake");
    return new FakeAiClient();
  }
}
