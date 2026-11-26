package nl.pitstop.webapp.controllers;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class PlanningDatesTest {

    @Test
    void parseOrNull_IsoDateOrDateTime_ElseNull() {
        assertThat(PlanningDates.parseOrNull("2026-11-26")).isEqualTo(LocalDateTime.of(2026, 11, 26, 0, 0));
        assertThat(PlanningDates.parseOrNull("2026-11-26T10:15")).isEqualTo(LocalDateTime.of(2026, 11, 26, 10, 15));
        assertThat(PlanningDates.parseOrNull("xyz")).isNull();
        assertThat(PlanningDates.parseOrNull(null)).isNull();
    }

    @Test
    void parseOrMinValue_Unreadable_IsDayOne() {
        assertThat(PlanningDates.parseOrMinValue("xyz")).isEqualTo(LocalDateTime.of(1, 1, 1, 0, 0));
        assertThat(PlanningDates.format(PlanningDates.parseOrMinValue(null))).isEqualTo("0001-01-01");
    }
}
