package com.codenova.backend.llm;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JsonExtractorTest {

    private final JsonExtractor extractor = new JsonExtractor();

    private int a(String raw) {
        JsonNode node = extractor.extract(raw);
        return node.get("a").asInt();
    }

    @Test
    void plainObject() {
        assertThat(a("{\"a\":1}")).isEqualTo(1);
    }

    @Test
    void fencedJson() {
        assertThat(a("```json\n{\"a\":1}\n```")).isEqualTo(1);
    }

    @Test
    void proseAroundJson() {
        assertThat(a("Sure! Here it is: {\"a\":1} Hope this helps")).isEqualTo(1);
    }

    @Test
    void trailingCommas() {
        JsonNode node = extractor.extract("{\"a\":[1,2,],}");
        assertThat(node.get("a").size()).isEqualTo(2);
    }

    @Test
    void singleQuotes() {
        assertThat(a("{'a': 1}")).isEqualTo(1);
    }

    @Test
    void thinkBlockRemoved() {
        assertThat(a("<think>maybe {x}</think>{\"a\":1}")).isEqualTo(1);
    }

    @Test
    void arrayRejected() {
        assertThatThrownBy(() -> extractor.extract("[1,2]"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("expected a JSON object");
    }

    @Test
    void noJsonRejected() {
        assertThatThrownBy(() -> extractor.extract("I cannot help"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("no JSON object in response");
    }

    @Test
    void emptyRejected() {
        assertThatThrownBy(() -> extractor.extract(""))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("empty response");
    }

    @Test
    void truncatedRejected() {
        assertThatThrownBy(() -> extractor.extract("{\"a\": [1, 2"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    record Shape(String name, int count) {
    }

    @Test
    void convertIgnoresUnknownFieldsAndNullPrimitives() {
        Shape shape = extractor.convert(extractor.extract("{\"name\":\"x\",\"count\":null,\"extra\":true}"), Shape.class);
        assertThat(shape).isEqualTo(new Shape("x", 0));
    }

    @Test
    void convertRejectsWrongStructure() {
        assertThatThrownBy(() -> extractor.convert(extractor.extract("{\"count\":{\"nested\":1}}"), Shape.class))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
