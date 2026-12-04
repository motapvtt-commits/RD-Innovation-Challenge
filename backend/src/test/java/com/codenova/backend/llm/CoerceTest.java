package com.codenova.backend.llm;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CoerceTest {

    private static final Set<String> STRENGTHS = Set.of("strong", "partial");

    @Test
    void oneOfNormalisesCaseAndSpace() {
        assertThat(Coerce.oneOf(" Strong ", STRENGTHS, "partial")).isEqualTo("strong");
    }

    @Test
    void oneOfFallsBackForUnknownOrNull() {
        assertThat(Coerce.oneOf("excellent", STRENGTHS, "partial")).isEqualTo("partial");
        assertThat(Coerce.oneOf(null, STRENGTHS, "partial")).isEqualTo("partial");
    }

    @Test
    void listDropsNullsAndNeverReturnsNull() {
        assertThat(Coerce.list(null)).isEmpty();
        assertThat(Coerce.list(Arrays.asList("a", null, "b"))).containsExactly("a", "b");
    }

    @Test
    void clampKeepsNullAndBoundsValues() {
        assertThat(Coerce.clamp(null, 0, 50)).isNull();
        assertThat(Coerce.clamp(-3.0, 0, 50)).isEqualTo(0.0);
        assertThat(Coerce.clamp(70.0, 0, 50)).isEqualTo(50.0);
        assertThat(Coerce.clamp(4.5, 0, 50)).isEqualTo(4.5);
        assertThat(Coerce.clamp(Double.NaN, 0, 50)).isNull();
    }

    @Test
    void listResultIsUsableAsList() {
        List<String> out = Coerce.list(List.of("x"));
        assertThat(out).containsExactly("x");
    }
}
