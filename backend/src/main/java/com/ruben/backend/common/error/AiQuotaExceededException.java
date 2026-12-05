package com.ruben.backend.common.error;

/** The usage limit of the AI provider has been reached; answered with 429. */
public class AiQuotaExceededException extends RuntimeException {

  public AiQuotaExceededException(String message) {
    super(message);
  }
}
