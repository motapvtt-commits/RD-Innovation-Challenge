package com.codenova.backend.common;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Converts objects to and from the JSON stored in the database's JSON columns. */
@Component
public class JsonStore {

    private final JsonMapper mapper;

    public JsonStore(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public String write(Object value) {
        return mapper.writeValueAsString(value);
    }

    public <T> T read(String json, Class<T> type) {
        return json == null ? null : mapper.readValue(json, type);
    }

    public JsonNode readTree(String json) {
        return json == null ? null : mapper.readTree(json);
    }
}
