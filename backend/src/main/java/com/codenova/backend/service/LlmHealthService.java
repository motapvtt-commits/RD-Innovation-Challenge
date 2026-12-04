package com.codenova.backend.service;

import com.codenova.backend.config.LlmProperties;
import com.codenova.backend.dto.LlmHealthResponse;
import com.codenova.backend.llm.ChatMessage;
import com.codenova.backend.llm.LlmClient;
import com.codenova.backend.llm.LlmException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Pings the LLM with a tiny prompt; the result is cached for 30 seconds. */
@Service
public class LlmHealthService {

    private static final Duration CACHE_FOR = Duration.ofSeconds(30);
    private static final JsonNode FORMAT = JsonMapper.builder().build().readTree(
            "{\"type\":\"object\",\"properties\":{\"ok\":{\"type\":\"boolean\"}},\"required\":[\"ok\"]}");
    private static final List<ChatMessage> PING = List.of(ChatMessage.user("Reply with the JSON object {\"ok\": true}"));

    private final LlmClient client;
    private final LlmProperties props;
    private final Clock clock;

    private LlmHealthResponse last;
    private Instant checkedAt;

    public LlmHealthService(LlmClient client, LlmProperties props, Clock clock) {
        this.client = client;
        this.props = props;
        this.clock = clock;
    }

    public synchronized LlmHealthResponse check() {
        Instant now = clock.instant();
        if (last != null && checkedAt.plus(CACHE_FOR).isAfter(now)) {
            return last;
        }
        last = ping(now);
        checkedAt = now;
        return last;
    }

    private LlmHealthResponse ping(Instant start) {
        try {
            client.chat(PING, FORMAT, 0);
            long latency = Math.max(0, Duration.between(start, clock.instant()).toMillis());
            return new LlmHealthResponse("ok", props.model(), latency);
        } catch (LlmException e) {
            String status = e.kind() == LlmException.Kind.MISCONFIGURED ? "misconfigured" : "unavailable";
            return new LlmHealthResponse(status, props.model(), null);
        }
    }
}
