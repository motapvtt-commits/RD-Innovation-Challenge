package com.codenova.backend.llm;

import com.codenova.backend.config.LlmProperties;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One HTTP call to Ollama's {@code /api/chat}; maps every failure to an {@link LlmException}. */
@Component
public class LlmClient {

    private final RestClient http;
    private final LlmProperties props;

    public LlmClient(RestClient llmRestClient, LlmProperties props) {
        this.http = llmRestClient;
        this.props = props;
    }

    public String chat(List<ChatMessage> messages, JsonNode format, double temperature) {
        if (props.chatUrl().isBlank()) {
            throw new LlmException(LlmException.Kind.MISCONFIGURED, "LLM_CHAT_URL is not set", 0);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", props.model());
        body.put("messages", messages);
        body.put("stream", false);
        body.put("think", false);
        if (format != null) {
            body.put("format", format);
        }
        body.put("options", Map.of("temperature", temperature, "num_ctx", props.numCtx()));

        ChatResponse response;
        try {
            response = http.post().uri(props.chatUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(h -> {
                        if (!props.apiKey().isBlank()) {
                            h.setBearerAuth(props.apiKey());
                        }
                    })
                    .body(body)
                    .retrieve()
                    .body(ChatResponse.class);
        } catch (ResourceAccessException e) {
            throw new LlmException(LlmException.Kind.UNAVAILABLE, "unreachable: " + e.getClass().getSimpleName(), 0);
        } catch (HttpStatusCodeException e) {
            int code = e.getStatusCode().value();
            boolean transient_ = code == 408 || code == 429 || code >= 500;
            throw new LlmException(transient_ ? LlmException.Kind.UNAVAILABLE : LlmException.Kind.MISCONFIGURED,
                    "http " + code, 0);
        } catch (RestClientException e) {
            throw new LlmException(LlmException.Kind.UNAVAILABLE, "unexpected response", 0);
        }

        if (response == null || response.message() == null || response.message().content() == null
                || response.message().content().isBlank() || "length".equals(response.doneReason())) {
            throw new LlmException(LlmException.Kind.UNAVAILABLE, "empty or truncated response", 0);
        }
        return response.message().content();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChatResponse(Message message, @JsonProperty("done_reason") String doneReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Message(String content) {
    }
}
