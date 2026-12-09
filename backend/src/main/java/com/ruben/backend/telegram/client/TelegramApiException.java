package com.ruben.backend.telegram.client;

/**
 * The Bot API did not do what was asked. It never has a cause: the message of a network error
 * contains the URL of the request, and the URL contains the bot token.
 */
public class TelegramApiException extends RuntimeException {

  private final String method;
  private final int status;

  /**
   * @param status the HTTP status, or 0 if there was no answer (network error, empty answer)
   * @param description the text that Telegram or the client gives, never the URL
   */
  public TelegramApiException(String method, int status, String description) {
    super(
        "Telegram "
            + method
            + " failed (status "
            + status
            + ")"
            + (description == null || description.isBlank() ? "" : ": " + description));
    this.method = method;
    this.status = status;
  }

  public String getMethod() {
    return method;
  }

  public int getStatus() {
    return status;
  }

  /** Another instance is polling with the same token. */
  public boolean isConflict() {
    return status == 409;
  }

  /** Telegram does not know the token (401 for a wrong one, 404 for a badly formed one). */
  public boolean isTokenRejected() {
    return status == 401 || status == 404;
  }
}
