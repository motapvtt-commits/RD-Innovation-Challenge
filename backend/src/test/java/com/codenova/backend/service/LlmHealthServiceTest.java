package com.codenova.backend.service;

import com.codenova.backend.config.LlmProperties;
import com.codenova.backend.dto.LlmHealthResponse;
import com.codenova.backend.llm.LlmClient;
import com.codenova.backend.llm.LlmException;
import com.codenova.backend.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LlmHealthServiceTest {

    private LlmClient client;
    private MutableClock clock;
    private LlmHealthService health;

    @BeforeEach
    void setUp() {
        client = mock(LlmClient.class);
        clock = new MutableClock();
        health = new LlmHealthService(client,
                new LlmProperties("http://llm.test/api/chat", "gemma4:26b", "", 120, 3, 2, 16384), clock);
    }

    @Test
    void okWithLatency() {
        when(client.chat(anyList(), any(), anyDouble())).thenReturn("{\"ok\":true}");
        LlmHealthResponse response = health.check();
        assertThat(response.status()).isEqualTo("ok");
        assertThat(response.model()).isEqualTo("gemma4:26b");
        assertThat(response.latencyMs()).isNotNull().isGreaterThanOrEqualTo(0L);
    }

    @Test
    void cachedForThirtySeconds() {
        when(client.chat(anyList(), any(), anyDouble())).thenReturn("{\"ok\":true}");
        health.check();
        health.check();
        verify(client, times(1)).chat(anyList(), any(), anyDouble());
        clock.advance(Duration.ofSeconds(31));
        health.check();
        verify(client, times(2)).chat(anyList(), any(), anyDouble());
    }

    @Test
    void unavailableMapping() {
        when(client.chat(anyList(), any(), anyDouble()))
                .thenThrow(new LlmException(LlmException.Kind.UNAVAILABLE, "down", 0));
        LlmHealthResponse response = health.check();
        assertThat(response.status()).isEqualTo("unavailable");
        assertThat(response.latencyMs()).isNull();
    }

    @Test
    void misconfiguredMapping() {
        when(client.chat(anyList(), any(), anyDouble()))
                .thenThrow(new LlmException(LlmException.Kind.MISCONFIGURED, "http 404", 0));
        assertThat(health.check().status()).isEqualTo("misconfigured");
    }
}
