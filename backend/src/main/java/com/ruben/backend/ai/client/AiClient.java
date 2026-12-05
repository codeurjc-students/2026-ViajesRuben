package com.ruben.backend.ai.client;

/** A provider of an AI model. The rest of the application does not use it directly. */
public interface AiClient {

  /**
   * Asks the model and returns the text of its answer.
   *
   * @param systemInstruction how the model has to behave
   * @param userPrompt what is asked
   * @param jsonResponse whether the answer has to be a JSON document
   */
  String generate(String systemInstruction, String userPrompt, boolean jsonResponse);

  /** Name of the model that answers. */
  String model();
}
