package com.ruben.backend.ai.config;

import com.ruben.backend.ai.client.AiClient;
import com.ruben.backend.ai.client.FakeAiClient;
import com.ruben.backend.ai.client.GeminiAiClient;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/** Chooses the AI provider from the configuration: Gemini with a key, the fake one without it. */
@Configuration
public class AiConfig {

  private static final Logger log = LoggerFactory.getLogger(AiConfig.class);

  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
  private static final Duration READ_TIMEOUT = Duration.ofSeconds(60);

  @Bean
  AiClient aiClient(AiProperties properties, JsonMapper jsonMapper) {
    if (!StringUtils.hasText(properties.apiKey())) {
      log.info("AI provider: fake (AI_API_KEY is empty)");
      return new FakeAiClient(jsonMapper);
    }
    log.info("AI provider: Gemini (model {})", properties.model());
    SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
    requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
    requestFactory.setReadTimeout(READ_TIMEOUT);
    // Stripped because a trailing line break in a secret would make an invalid header.
    return new GeminiAiClient(
        RestClient.builder().requestFactory(requestFactory),
        properties.apiKey().strip(),
        properties.model());
  }
}
