package com.codenova.backend.llm;

import com.codenova.backend.config.LlmProperties;
import com.codenova.backend.entity.LlmCache;
import com.codenova.backend.repository.LlmCacheRepository;
import com.codenova.backend.support.MutableClock;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LlmServiceTest {

    record Probe(@NotBlank String summary) {
    }

    private LlmClient client;
    private LlmCacheRepository cache;
    private final List<Duration> sleeps = new ArrayList<>();
    private LlmService service;
    private final MutableClock clock = new MutableClock();

    @BeforeEach
    void setUp() {
        client = mock(LlmClient.class);
        cache = mock(LlmCacheRepository.class);
        when(cache.findById(anyString())).thenReturn(Optional.empty());
        LlmProperties props = new LlmProperties("http://llm.test/api/chat", "gemma4:26b", "", 120, 3, 2, 16384);
        service = new LlmService(client, new PromptRegistry(), new JsonExtractor(),
                new CircuitBreaker(3, Duration.ofSeconds(60), clock), cache,
                Validation.buildDefaultValidatorFactory().getValidator(), d -> {
                    sleeps.add(d);
                    clock.advance(d);
                }, props, clock);
    }

    private static LlmException unavailable() {
        return new LlmException(LlmException.Kind.UNAVAILABLE, "http 503", 0);
    }

    @Test
    void returnsLlmResultAndCaches() {
        when(client.chat(anyList(), any(), anyDouble())).thenReturn("```json{\"summary\":\"x\"}```");

        LlmResult<Probe> result = service.callJson(Task.GAP_ANALYSIS, "user text", Probe.class, false);

        assertThat(result.value().summary()).isEqualTo("x");
        assertThat(result.meta().source()).isEqualTo("llm");
        assertThat(result.meta().attempts()).isEqualTo(1);
        ArgumentCaptor<LlmCache> saved = ArgumentCaptor.forClass(LlmCache.class);
        verify(cache).save(saved.capture());
        assertThat(saved.getValue().getCacheKey()).matches("^[0-9a-f]{64}$");
        assertThat(saved.getValue().getTask()).isEqualTo("gap_analysis@v1");
    }

    @Test
    void cacheHitSkipsModel() {
        when(cache.findById(anyString())).thenReturn(Optional.of(new LlmCache("k", "gap_analysis@v1", "{\"summary\":\"x\"}")));

        LlmResult<Probe> result = service.callJson(Task.GAP_ANALYSIS, "user text", Probe.class, false);

        assertThat(result.value().summary()).isEqualTo("x");
        assertThat(result.meta().source()).isEqualTo("cache");
        assertThat(result.meta().attempts()).isZero();
        verify(client, never()).chat(anyList(), any(), anyDouble());
    }

    @Test
    void forceSkipsCache() {
        when(cache.findById(anyString())).thenReturn(Optional.of(new LlmCache("k", "gap_analysis@v1", "{\"summary\":\"x\"}")));
        when(client.chat(anyList(), any(), anyDouble())).thenReturn("{\"summary\":\"fresh\"}");

        LlmResult<Probe> result = service.callJson(Task.GAP_ANALYSIS, "user text", Probe.class, true);

        assertThat(result.value().summary()).isEqualTo("fresh");
        verify(client, times(1)).chat(anyList(), any(), anyDouble());
    }

    @Test
    @SuppressWarnings("unchecked")
    void repairsWrongSchema() {
        when(client.chat(anyList(), any(), anyDouble())).thenReturn("{\"result\":\"ok\"}", "{\"summary\":\"x\"}");

        LlmResult<Probe> result = service.callJson(Task.GAP_ANALYSIS, "user text", Probe.class, false);

        assertThat(result.meta().attempts()).isEqualTo(2);
        ArgumentCaptor<List<ChatMessage>> messages = ArgumentCaptor.forClass(List.class);
        verify(client, times(2)).chat(messages.capture(), any(), anyDouble());
        List<ChatMessage> second = messages.getAllValues().get(1);
        assertThat(second).hasSize(4);
        assertThat(second.get(2).role()).isEqualTo("assistant");
        assertThat(second.get(3).content()).startsWith("Your previous reply could not be used:");
    }

    @Test
    void alwaysInvalidThrowsInvalidOutput() {
        when(client.chat(anyList(), any(), anyDouble())).thenReturn("I cannot help");

        assertThatThrownBy(() -> service.callJson(Task.GAP_ANALYSIS, "user text", Probe.class, false))
                .isInstanceOf(LlmException.class)
                .satisfies(e -> {
                    LlmException ex = (LlmException) e;
                    assertThat(ex.kind()).isEqualTo(LlmException.Kind.INVALID_OUTPUT);
                    assertThat(ex.attempts()).isEqualTo(3);
                });
        verify(cache, never()).save(any());
    }

    @Test
    void retriesTransportErrors() {
        when(client.chat(anyList(), any(), anyDouble()))
                .thenThrow(unavailable(), unavailable())
                .thenReturn("{\"summary\":\"x\"}");

        LlmResult<Probe> result = service.callJson(Task.GAP_ANALYSIS, "user text", Probe.class, false);

        assertThat(result.meta().attempts()).isEqualTo(3);
        assertThat(sleeps).containsExactly(Duration.ofSeconds(1), Duration.ofSeconds(2));
    }

    @Test
    void misconfiguredStopsImmediately() {
        when(client.chat(anyList(), any(), anyDouble()))
                .thenThrow(new LlmException(LlmException.Kind.MISCONFIGURED, "http 404", 0));

        assertThatThrownBy(() -> service.callJson(Task.GAP_ANALYSIS, "user text", Probe.class, false))
                .isInstanceOf(LlmException.class)
                .extracting("kind").isEqualTo(LlmException.Kind.MISCONFIGURED);
        verify(client, times(1)).chat(anyList(), any(), anyDouble());
        assertThat(sleeps).isEmpty();
    }

    @Test
    void openCircuitFailsFast() {
        when(client.chat(anyList(), any(), anyDouble())).thenThrow(unavailable());
        assertThatThrownBy(() -> service.callJson(Task.GAP_ANALYSIS, "one", Probe.class, false))
                .isInstanceOf(LlmException.class);

        assertThatThrownBy(() -> service.callJson(Task.GAP_ANALYSIS, "two", Probe.class, false))
                .isInstanceOf(LlmException.class)
                .hasMessage("circuit open")
                .extracting("kind").isEqualTo(LlmException.Kind.UNAVAILABLE);
        verify(client, times(3)).chat(anyList(), any(), anyDouble());
    }

    @Test
    void slowTimeoutIsNotRetriedPastTheBudget() {
        when(client.chat(anyList(), any(), anyDouble())).thenAnswer(inv -> {
            clock.advance(Duration.ofSeconds(120));
            throw new LlmException(LlmException.Kind.UNAVAILABLE, "read timeout", 0);
        });

        // 120 s used; another attempt could end at 120 + 1 + 120 = 241 s, past the 240 s budget
        assertThatThrownBy(() -> service.callJson(Task.GAP_ANALYSIS, "user text", Probe.class, false))
                .isInstanceOf(LlmException.class)
                .satisfies(e -> assertThat(((LlmException) e).attempts()).isEqualTo(1));
        verify(client, times(1)).chat(anyList(), any(), anyDouble());
        assertThat(sleeps).isEmpty();
    }

    @Test
    void slowInvalidReplyIsNotRepairedPastTheBudget() {
        when(client.chat(anyList(), any(), anyDouble())).thenAnswer(inv -> {
            clock.advance(Duration.ofSeconds(130));
            return "I cannot help";
        });

        assertThatThrownBy(() -> service.callJson(Task.GAP_ANALYSIS, "user text", Probe.class, false))
                .isInstanceOf(LlmException.class)
                .satisfies(e -> {
                    LlmException ex = (LlmException) e;
                    assertThat(ex.kind()).isEqualTo(LlmException.Kind.INVALID_OUTPUT);
                    assertThat(ex.attempts()).isEqualTo(1);
                });
    }

    @Test
    void retriesWhileTheBudgetAllows() {
        when(client.chat(anyList(), any(), anyDouble()))
                .thenAnswer(inv -> {
                    clock.advance(Duration.ofSeconds(60));
                    throw unavailable();
                })
                .thenThrow(unavailable())
                .thenReturn("{\"summary\":\"x\"}");

        LlmResult<Probe> result = service.callJson(Task.GAP_ANALYSIS, "user text", Probe.class, false);

        assertThat(result.meta().attempts()).isEqualTo(3);
    }
}
