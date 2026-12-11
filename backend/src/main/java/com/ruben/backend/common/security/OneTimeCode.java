package com.ruben.backend.common.security;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * The one-time codes that travel inside the `t.me` links to the Telegram bot (A3, A4): random,
 * URL-safe and within what Telegram accepts as a `start` or `startgroup` parameter.
 */
public final class OneTimeCode {

  private static final int BYTES = 32;
  private static final Pattern WELL_FORMED = Pattern.compile("[A-Za-z0-9_-]{1,64}");
  private static final SecureRandom RANDOM = new SecureRandom();

  private OneTimeCode() {}

  /** 32 random bytes as 43 URL-safe characters. */
  public static String generate() {
    byte[] bytes = new byte[BYTES];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /** Whether the text can be a code at all; null cannot. */
  public static boolean isWellFormed(String code) {
    return code != null && WELL_FORMED.matcher(code).matches();
  }
}
