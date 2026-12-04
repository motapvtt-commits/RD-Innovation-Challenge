package com.codenova.backend.llm;

import java.time.Duration;

/** Waits between retries; a seam so tests do not sleep. */
@FunctionalInterface
public interface Sleeper {
    void sleep(Duration duration);
}
