package com.ruben.backend.telegram.config;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.util.StringUtils;

/** Matches when `app.telegram.bot-token` has a value that is not blank. */
class TelegramTokenCondition implements Condition {

  private static final String TOKEN_PROPERTY = "app.telegram.bot-token";

  @Override
  public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
    return hasToken(context);
  }

  private static boolean hasToken(ConditionContext context) {
    return StringUtils.hasText(context.getEnvironment().getProperty(TOKEN_PROPERTY));
  }

  /** The opposite: matches when there is no token, so the bot is disabled. */
  static class Absent implements Condition {

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
      return !hasToken(context);
    }
  }
}
