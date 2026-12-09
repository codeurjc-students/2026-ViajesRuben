package com.ruben.backend.telegram.polling;

import java.time.Duration;

/** Waits; the tests replace it so that they never wait for real. */
@FunctionalInterface
public interface Sleeper {

  void sleep(Duration duration) throws InterruptedException;
}
