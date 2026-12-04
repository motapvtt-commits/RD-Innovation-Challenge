package com.codenova.backend.config;

import com.codenova.backend.llm.CircuitBreaker;
import com.codenova.backend.llm.LlmException;
import com.codenova.backend.llm.Sleeper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;

@Configuration
public class AppConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    Sleeper sleeper() {
        return duration -> {
            try {
                Thread.sleep(duration);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new LlmException(LlmException.Kind.UNAVAILABLE, "interrupted", 0);
            }
        };
    }

    @Bean
    CircuitBreaker circuitBreaker(Clock clock) {
        return new CircuitBreaker(3, Duration.ofSeconds(60), clock);
    }
}
