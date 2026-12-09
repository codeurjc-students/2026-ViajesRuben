package com.ruben.backend.telegram.service;

import com.ruben.backend.telegram.dto.Update;

/**
 * Receives every update that the bot gets. A handler ignores the updates that are not for it. A
 * handler that throws only loses that update: the poller goes on with the next one.
 */
public interface TelegramUpdateHandler {

  void handle(Update update);
}
