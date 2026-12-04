package com.codenova.backend.llm;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;

/** Loads every prompt and schema from {@code classpath:prompts/} once; a missing file fails startup. */
@Component
public class PromptRegistry {

    private static final String RULES_PLACEHOLDER = "{RULES}";

    private final Map<Task, PromptSpec> specs = new EnumMap<>(Task.class);

    public PromptRegistry() {
        JsonMapper mapper = JsonMapper.builder().build();
        String rules = read("_rules.txt").strip();
        for (Task task : Task.values()) {
            String template = read(task.fileName() + ".txt").strip();
            if (!template.contains(RULES_PLACEHOLDER)) {
                throw new IllegalStateException("Prompt " + task.fileName() + ".txt has no " + RULES_PLACEHOLDER + " line");
            }
            String system = template.replace(RULES_PLACEHOLDER, rules);
            JsonNode schema = mapper.readTree(read(task.fileName() + ".schema.json"));
            if (!schema.isObject() || !"object".equals(schema.path("type").asString(""))) {
                throw new IllegalStateException("Schema " + task.fileName() + ".schema.json must describe an object");
            }
            specs.put(task, new PromptSpec(task, system, schema));
        }
    }

    public PromptSpec get(Task task) {
        return specs.get(task);
    }

    private static String read(String file) {
        try {
            return new ClassPathResource("prompts/" + file).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Missing prompt file prompts/" + file, e);
        }
    }
}
