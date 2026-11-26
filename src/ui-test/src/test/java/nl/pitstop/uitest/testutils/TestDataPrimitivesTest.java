package nl.pitstop.uitest.testutils;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.regex.Pattern;
import org.junit.jupiter.api.RepeatedTest;

/**
 * Offline guard: the scenario registers a vehicle with a generated license number, so every generated number must
 * pass the VehicleManagementAPI's check (copied from {@code VehiclesController}; flags as there, known issue Q36).
 */
class TestDataPrimitivesTest {

    private static final Pattern LICENSE_NUMBER = Pattern.compile(
            "^((\\d{1,3}|[a-z]{1,3})-){2}(\\d{1,3}|[a-z]{1,3})$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS | Pattern.UNIX_LINES);

    @RepeatedTest(200)
    void generateRandomLicenseNumber_IsAcceptedByTheVehicleApi() {
        assertThat(TestDataPrimitives.generateRandomLicenseNumber()).matches(LICENSE_NUMBER);
    }
}
