package com.codenova.backend.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ScoringServiceTest {

    private final ScoringService scoring = new ScoringService();

    @Test
    void perfectScore() {
        assertThat(scoring.score(1, 1, 1, 1)).isCloseTo(100.0, within(1e-9));
    }

    @Test
    void weightedScore() {
        assertThat(scoring.score(0.75, 0.5, 0.8, 1.0)).isCloseTo(74.75, within(1e-9));
    }

    @Test
    void experienceFactor() {
        assertThat(scoring.experienceFactor(null, 5.0)).isEqualTo(0.5);
        assertThat(scoring.experienceFactor(4.0, 5.0)).isCloseTo(0.8, within(1e-9));
        assertThat(scoring.experienceFactor(6.0, 5.0)).isEqualTo(1.0);
        assertThat(scoring.experienceFactor(3.0, null)).isEqualTo(1.0);
        assertThat(scoring.experienceFactor(null, 0.0)).isEqualTo(1.0);
    }

    @Test
    void educationFactor() {
        assertThat(scoring.educationFactor(false, false)).isEqualTo(1.0);
        assertThat(scoring.educationFactor(true, false)).isEqualTo(0.5);
        assertThat(scoring.educationFactor(true, true)).isEqualTo(1.0);
    }
}
