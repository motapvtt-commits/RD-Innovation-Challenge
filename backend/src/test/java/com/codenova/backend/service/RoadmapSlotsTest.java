package com.codenova.backend.service;

import com.codenova.backend.dto.applicant.Slot;
import com.codenova.backend.error.ApiException;
import com.codenova.backend.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RoadmapSlotsTest {

    private final RoadmapSlots slots = new RoadmapSlots();

    @Test
    void convertsUnits() {
        assertThat(slots.weeks(3, "months")).isEqualTo(12);
        assertThat(slots.weeks(4, "weeks")).isEqualTo(4);
        assertThat(slots.weeks(13, "months")).isEqualTo(52);
    }

    @Test
    void rejectsOutOfRange() {
        assertThatThrownBy(() -> slots.weeks(0, "weeks")).isInstanceOf(ApiException.class)
                .hasMessage("Timeframe must be 1–52 weeks").extracting("code").isEqualTo(ErrorCode.VALIDATION_ERROR);
        assertThatThrownBy(() -> slots.weeks(14, "months")).isInstanceOf(ApiException.class)
                .hasMessage("Timeframe must be 1–52 weeks");
        assertThatThrownBy(() -> slots.weeks(1, "years")).isInstanceOf(ApiException.class)
                .hasMessage("timeframeUnit must be weeks or months").extracting("code").isEqualTo(ErrorCode.VALIDATION_ERROR);
    }

    @Test
    void slotCounts() {
        assertThat(slots.slots(4)).hasSize(4);
        assertThat(slots.slots(12)).hasSize(6);
        assertThat(slots.slots(24)).hasSize(6);
        assertThat(slots.slots(10)).hasSize(5);
    }

    @Test
    void unevenLastSlot() {
        assertThat(slots.slots(7)).containsExactly(
                new Slot(1, 1, 2), new Slot(2, 3, 4), new Slot(3, 5, 6), new Slot(4, 7, 7));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 6, 7, 16, 17, 52})
    void slotsAreContiguous(int weeks) {
        List<Slot> list = slots.slots(weeks);
        assertThat(list.get(0).startWeek()).isEqualTo(1);
        for (int i = 1; i < list.size(); i++) {
            assertThat(list.get(i).startWeek()).isEqualTo(list.get(i - 1).endWeek() + 1);
            assertThat(list.get(i).slot()).isEqualTo(i + 1);
        }
        assertThat(list.get(list.size() - 1).endWeek()).isEqualTo(weeks);
    }

    @Test
    void labels() {
        assertThat(slots.label(3, "months")).isEqualTo("3 months");
        assertThat(slots.label(1, "weeks")).isEqualTo("1 week");
        assertThat(slots.label(1, "months")).isEqualTo("1 month");
        assertThat(slots.label(4, "weeks")).isEqualTo("4 weeks");
    }
}
