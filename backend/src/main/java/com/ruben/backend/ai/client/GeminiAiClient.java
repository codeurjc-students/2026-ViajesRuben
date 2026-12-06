package com.ruben.backend.ai.client;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ruben.backend.ai.entity.AiRequestType;
import com.ruben.backend.common.error.AiQuotaExceededException;
import com.ruben.backend.common.error.AiUnavailableException;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Google Gemini through its REST API (`generateContent`). It never retries, because the quota is
 * small, and it never logs the key or the prompt.
 */
public class GeminiAiClient implements AiClient {

  private static final Logger log = LoggerFactory.getLogger(GeminiAiClient.class);

  private static final String BASE_URL = "https://generativelanguage.googleapis.com";
  private static final String API_KEY_HEADER = "x-goog-api-key";

  private static final String QUOTA_MESSAGE =
      "The AI service has reached its usage limit. Try again later.";
  private static final String UNAVAILABLE_MESSAGE = "The AI service is not available right now.";
  private static final String TIMEOUT_MESSAGE = "The AI service took too long to answer.";
  private static final String INVALID_RESPONSE_MESSAGE =
      "The AI service returned an invalid response.";

  private final RestClient restClient;
  private final String model;

  /**
   * @param builder already holds the request factory, with its timeouts
   */
  public GeminiAiClient(RestClient.Builder builder, String apiKey, String model) {
    this.restClient = builder.baseUrl(BASE_URL).defaultHeader(API_KEY_HEADER, apiKey).build();
    this.model = model;
  }

  /**
   * @throws AiQuotaExceededException if Gemini answers 429
   * @throws AiUnavailableException on any other failure
   */
  @Override
  public String generate(
      AiRequestType type, String systemInstruction, String userPrompt, boolean jsonResponse) {
    GenerateRequest body =
        new GenerateRequest(
            Content.of(null, systemInstruction),
            List.of(Content.of("user", userPrompt)),
            jsonResponse ? new GenerationConfig("application/json") : null);
    try {
      GenerateResponse response =
          restClient
              .post()
              .uri("/v1beta/models/{model}:generateContent", model)
              .contentType(MediaType.APPLICATION_JSON)
              .body(body)
              .retrieve()
              .body(GenerateResponse.class);
      return textOf(response);
    } catch (RestClientResponseException e) {
      log.warn("Gemini answered {} for model {}", e.getStatusCode().value(), model);
      if (e.getStatusCode().isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)) {
        throw new AiQuotaExceededException(QUOTA_MESSAGE);
      }
      throw new AiUnavailableException(UNAVAILABLE_MESSAGE);
    } catch (ResourceAccessException e) {
      throw noAnswer(e);
    } catch (RestClientException e) {
      // The timeout can also expire while the body is being read.
      if (e.getMostSpecificCause() instanceof SocketTimeoutException) {
        throw noAnswer(e);
      }
      throw invalidResponse();
    }
  }

  @Override
  public String model() {
    return model;
  }

  private String textOf(GenerateResponse response) {
    if (response == null || response.candidates() == null || response.candidates().isEmpty()) {
      throw invalidResponse();
    }
    Content content = response.candidates().getFirst().content();
    if (content == null || content.parts() == null) {
      throw invalidResponse();
    }
    String text =
        content.parts().stream()
            .map(Part::text)
            .filter(Objects::nonNull)
            .collect(Collectors.joining());
    if (text.isBlank()) {
      throw invalidResponse();
    }
    return text;
  }

  private AiUnavailableException noAnswer(RestClientException e) {
    log.warn(
        "No answer from Gemini for model {}: {}",
        model,
        e.getMostSpecificCause().getClass().getSimpleName());
    return new AiUnavailableException(TIMEOUT_MESSAGE);
  }

  private AiUnavailableException invalidResponse() {
    log.warn("Invalid response from Gemini for model {}", model);
    return new AiUnavailableException(INVALID_RESPONSE_MESSAGE);
  }

  @JsonInclude(JsonInclude.Include.NON_NULL)
  private record GenerateRequest(
      Content systemInstruction, List<Content> contents, GenerationConfig generationConfig) {}

  private record GenerationConfig(String responseMimeType) {}

  @JsonInclude(JsonInclude.Include.NON_NULL)
  private record Content(String role, List<Part> parts) {

    static Content of(String role, String text) {
      return new Content(role, List.of(new Part(text)));
    }
  }

  private record Part(String text) {}

  private record GenerateResponse(List<Candidate> candidates) {}

  private record Candidate(Content content) {}
}
