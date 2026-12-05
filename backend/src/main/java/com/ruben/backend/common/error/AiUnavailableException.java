package com.ruben.backend.common.error;

/** The AI provider failed or gave no usable answer; answered with 503. */
public class AiUnavailableException extends RuntimeException {

  public AiUnavailableException(String message) {
    super(message);
  }
}
