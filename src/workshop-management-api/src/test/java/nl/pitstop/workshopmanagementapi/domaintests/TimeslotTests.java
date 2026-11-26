package nl.pitstop.workshopmanagementapi.domaintests;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import nl.pitstop.workshopmanagementapi.domain.valueobjects.Timeslot;
import org.junit.jupiter.api.Test;

class TimeslotTests {

    @Test
    void overlapsWith_PartialOverlapLeft_ReturnsTrue() {
        var slot1 = Timeslot.create(today(8), today(12));
        var slot2 = Timeslot.create(today(10), today(14));

        assertThat(slot1.overlapsWith(slot2)).isTrue();
    }

    @Test
    void overlapsWith_PartialOverlapRight_ReturnsTrue() {
        var slot1 = Timeslot.create(today(10), today(14));
        var slot2 = Timeslot.create(today(8), today(12));

        assertThat(slot1.overlapsWith(slot2)).isTrue();
    }

    @Test
    void overlapsWith_SecondSlotWithinFirst_ReturnsTrue() {
        // job 1: 09:00-12:00, job 2: 10:00-11:00
        var slot1 = Timeslot.create(today(9), today(12));
        var slot2 = Timeslot.create(today(10), today(11));

        assertThat(slot1.overlapsWith(slot2)).isTrue();
    }

    @Test
    void overlapsWith_FirstSlotWithinSecond_ReturnsTrue() {
        var slot1 = Timeslot.create(today(10), today(11));
        var slot2 = Timeslot.create(today(9), today(12));

        assertThat(slot1.overlapsWith(slot2)).isTrue();
    }

    @Test
    void overlapsWith_IdenticalSlots_ReturnsTrue() {
        var slot1 = Timeslot.create(today(9), today(12));
        var slot2 = Timeslot.create(today(9), today(12));

        assertThat(slot1.overlapsWith(slot2)).isTrue();
    }

    @Test
    void overlapsWith_NoOverlap_ReturnsFalse() {
        var slot1 = Timeslot.create(today(8), today(10));
        var slot2 = Timeslot.create(today(12), today(14));

        assertThat(slot1.overlapsWith(slot2)).isFalse();
    }

    @Test
    void overlapsWith_TouchingEndpoints_ReturnsFalse() {
        // Adjacent slots (one ends when the other starts) should not overlap
        var slot1 = Timeslot.create(today(8), today(10));
        var slot2 = Timeslot.create(today(10), today(12));

        assertThat(slot1.overlapsWith(slot2)).isFalse();
    }

    @Test
    void overlapsWith_DateTimeOverload_ReturnsTrue() {
        var slot = Timeslot.create(today(9), today(12));

        assertThat(slot.overlapsWith(today(10), today(11))).isTrue();
    }

    private static LocalDateTime today(int hour) {
        return LocalDate.now().atStartOfDay().plusHours(hour);
    }
}
