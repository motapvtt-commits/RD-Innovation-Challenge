package com.codenova.backend.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IdsTest {

    @Test
    void idHasPrefixAndTenHexChars() {
        assertThat(Ids.newId("doc")).matches("^doc_[0-9a-f]{10}$");
        assertThat(Ids.newId("doc")).isNotEqualTo(Ids.newId("doc"));
    }
}
