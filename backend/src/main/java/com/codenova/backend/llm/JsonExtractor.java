package com.codenova.backend.llm;

import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.json.JsonReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pulls one JSON object out of a model reply that may carry think blocks, code fences, prose or
 * small syntax slips. Failures are {@link IllegalArgumentException}s whose message is a short reason
 * that is safe to send back to the model in a repair prompt.
 */
@Component
public class JsonExtractor {

    private static final Pattern THINK = Pattern.compile("(?is)<think(?:ing)?>.*?</think(?:ing)?>");
    private static final Pattern FENCE = Pattern.compile("(?s)```(?:json|JSON)?\\s*(.*?)```");

    private final JsonMapper mapper = JsonMapper.builder()
            .enable(JsonReadFeature.ALLOW_TRAILING_COMMA, JsonReadFeature.ALLOW_SINGLE_QUOTES,
                    JsonReadFeature.ALLOW_UNQUOTED_PROPERTY_NAMES, JsonReadFeature.ALLOW_JAVA_COMMENTS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .build();

    public JsonNode extract(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("empty response");
        }
        String text = THINK.matcher(raw).replaceAll("").strip();
        if (text.isEmpty()) {
            throw new IllegalArgumentException("empty response");
        }
        Matcher fence = FENCE.matcher(text);
        if (fence.find()) {
            text = fence.group(1).strip();
        }
        JsonNode node;
        try {
            node = mapper.readTree(text);
        } catch (JacksonException first) {
            node = parseOutermostObject(text);
        }
        if (node == null || !node.isObject()) {
            throw new IllegalArgumentException("expected a JSON object");
        }
        return node;
    }

    public <T> T convert(JsonNode node, Class<T> type) {
        try {
            return mapper.treeToValue(node, type);
        } catch (JacksonException | IllegalArgumentException e) {
            throw new IllegalArgumentException("JSON does not match the schema: " + reason(e));
        }
    }

    private JsonNode parseOutermostObject(String text) {
        int start = text.indexOf('{');
        if (start < 0) {
            throw new IllegalArgumentException("no JSON object in response");
        }
        int end = text.lastIndexOf('}');
        if (end <= start) {
            throw new IllegalArgumentException("JSON object is incomplete");
        }
        try {
            return mapper.readTree(text.substring(start, end + 1));
        } catch (JacksonException e) {
            throw new IllegalArgumentException("invalid JSON: " + reason(e));
        }
    }

    private static String reason(Exception e) {
        String message = e instanceof JacksonException je ? je.getOriginalMessage() : e.getMessage();
        return message == null ? e.getClass().getSimpleName() : message;
    }
}
