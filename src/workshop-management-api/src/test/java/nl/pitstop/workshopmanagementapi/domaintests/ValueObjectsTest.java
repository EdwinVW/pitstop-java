package nl.pitstop.workshopmanagementapi.domaintests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;

import nl.pitstop.workshopmanagementapi.domain.exceptions.InvalidValueException;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.LicenseNumber;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.Timeslot;
import org.junit.jupiter.api.Test;

class ValueObjectsTest {

    @Test
    void creating_A_LicenseNumber_With_An_Invalid_Format_Should_Throw_Exception() {
        // arrange
        String licenseNumber = "123456";

        // act
        var thrownException =
                assertThrows(InvalidValueException.class, () -> LicenseNumber.create(licenseNumber));

        // assert
        assertThat(thrownException.getMessage())
                .isEqualTo("The specified license-number '" + licenseNumber + "' is not in the correct format.");
    }

    @Test
    void creating_A_TimeSlot_With_A_StartTime_After_EndTime_Should_Throw_Exception() {
        // arrange
        LocalDateTime startTime = LocalDateTime.now();
        LocalDateTime endTime = startTime.minusHours(2);

        // act
        var thrownException =
                assertThrows(InvalidValueException.class, () -> Timeslot.create(startTime, endTime));

        // assert
        assertThat(thrownException.getMessage())
                .isEqualTo("The specified start-time may not be after the specified end-time.");
    }
}
