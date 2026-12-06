package com.ruben.backend.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.ruben.backend.ai.entity.AiRequestType;
import com.ruben.backend.common.error.AiQuotaExceededException;
import com.ruben.backend.common.error.AiUnavailableException;
import java.io.IOException;
import java.io.InputStream;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

@Tag("A1")
@Tag("A2")
class GeminiAiClientUnitTest {

  private static final String URL =
      "https://generativelanguage.googleapis.com/v1beta/models/test-model:generateContent";

  private static final String ANSWER =
      """
      {"candidates": [{"content": {"role": "model", "parts": [{"text": "Day one: "}, {"text": "Rome"}]},
                       "finishReason": "STOP"}],
       "usageMetadata": {"totalTokenCount": 12}}
      """;

  private static final String INVALID_RESPONSE = "The AI service returned an invalid response.";
  private static final String UNAVAILABLE = "The AI service is not available right now.";
  private static final String TIMEOUT = "The AI service took too long to answer.";

  private MockRestServiceServer server;
  private GeminiAiClient client;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
    client = new GeminiAiClient(builder, "test-key", "test-model");
  }

  @Test
  void callsTheModelWithTheKeyInTheHeaderAndReturnsTheText() {
    // The exact URL also proves that the key is not part of it.
    server
        .expect(requestTo(URL))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("x-goog-api-key", "test-key"))
        .andExpect(content().contentType(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.systemInstruction.parts[0].text").value("You plan trips"))
        .andExpect(jsonPath("$.systemInstruction.role").doesNotExist())
        .andExpect(jsonPath("$.contents[0].role").value("user"))
        .andExpect(jsonPath("$.contents[0].parts[0].text").value("Three days in Rome"))
        .andExpect(jsonPath("$.generationConfig").doesNotExist())
        .andRespond(withSuccess(ANSWER, MediaType.APPLICATION_JSON));

    String answer =
        client.generate(AiRequestType.GENERATE, "You plan trips", "Three days in Rome", false);

    assertThat(answer).isEqualTo("Day one: Rome");
    server.verify();
  }

  @Test
  void asksForJsonWhenRequested() {
    server
        .expect(requestTo(URL))
        .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
        .andRespond(withSuccess(ANSWER, MediaType.APPLICATION_JSON));

    client.generate(AiRequestType.GENERATE, "You plan trips", "Three days in Rome", true);

    server.verify();
  }

  @Test
  void reportsAnExhaustedQuotaWithoutRetrying() {
    // A second request would fail the test: only one is expected.
    server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

    assertThatThrownBy(this::ask)
        .isInstanceOf(AiQuotaExceededException.class)
        .hasMessage("The AI service has reached its usage limit. Try again later.");
    server.verify();
  }

  @ParameterizedTest
  @ValueSource(ints = {400, 403, 404, 500, 503})
  void reportsAnyOtherErrorStatusAsUnavailable(int status) {
    server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.valueOf(status)));

    assertUnavailable(UNAVAILABLE);
    server.verify();
  }

  @Test
  void reportsATimeout() {
    server.expect(requestTo(URL)).andRespond(withException(new SocketTimeoutException()));

    assertUnavailable(TIMEOUT);
  }

  @Test
  void reportsATimeoutWhileReadingTheBody() {
    InputStream stalled =
        new InputStream() {
          @Override
          public int read() throws IOException {
            throw new SocketTimeoutException("Read timed out");
          }
        };
    ResponseCreator stalledBody =
        request -> {
          MockClientHttpResponse response = new MockClientHttpResponse(stalled, HttpStatus.OK);
          response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
          return response;
        };
    server.expect(requestTo(URL)).andRespond(stalledBody);

    assertUnavailable(TIMEOUT);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "not json",
        "{}",
        "{\"candidates\": []}",
        "{\"candidates\": [{\"finishReason\": \"SAFETY\"}]}",
        "{\"candidates\": [{\"content\": {\"role\": \"model\"}}]}",
        "{\"candidates\": [{\"content\": {\"parts\": [{}]}}]}",
        ""
      })
  void reportsAResponseWithoutText(String body) {
    server.expect(requestTo(URL)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

    assertUnavailable(INVALID_RESPONSE);
  }

  private String ask() {
    return client.generate(AiRequestType.GENERATE, "You plan trips", "Three days in Rome", false);
  }

  private void assertUnavailable(String message) {
    assertThatThrownBy(this::ask).isInstanceOf(AiUnavailableException.class).hasMessage(message);
  }
}
