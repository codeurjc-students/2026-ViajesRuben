package com.ruben.backend.ai.client;

/**
 * Provider without network and with fixed answers, used by the tests and when there is no API key.
 */
public class FakeAiClient implements AiClient {

  static final String MODEL = "fake";
  static final String TEXT_ANSWER = "This is an answer from the fake AI provider.";
  static final String JSON_ANSWER = "{}";

  @Override
  public String generate(String systemInstruction, String userPrompt, boolean jsonResponse) {
    return jsonResponse ? JSON_ANSWER : TEXT_ANSWER;
  }

  @Override
  public String model() {
    return MODEL;
  }
}
