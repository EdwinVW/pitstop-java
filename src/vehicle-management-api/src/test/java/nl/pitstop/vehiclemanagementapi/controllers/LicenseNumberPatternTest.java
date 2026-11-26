package nl.pitstop.vehiclemanagementapi.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests for the license-number check of {@link VehiclesController} (known issue Q36): they pin how
 * lenient the pattern with its flags is, including the Unicode and line-terminator edge cases. Non-ASCII characters are built from their code
 * points ({@link #cp}), so the test source stays plain ASCII.
 */
class LicenseNumberPatternTest {

    static Stream<Arguments> licenseNumbers() {
        return Stream.of(
                // valid formats, any case (CASE_INSENSITIVE)
                Arguments.of("AB-123-C", true),
                Arguments.of("ab-123-c", true),
                Arguments.of("Ab-1-xYz", true),
                Arguments.of("1-2-3", true),
                // $ also matches before a final "\n", but not before "\r" or other line terminators (UNIX_LINES)
                Arguments.of("AB-12-CD\n", true),
                Arguments.of("AB-12-CD\r", false),
                Arguments.of("AB-12-CD\r\n", false),
                Arguments.of("AB-12-CD\n\n", false),
                Arguments.of("AB-12-CD" + cp(0x0085), false),
                Arguments.of("AB-12-CD" + cp(0x2028), false),
                Arguments.of("\nAB-12-CD", false),
                // \d matches every Unicode decimal digit (here Arabic-Indic one and two)
                Arguments.of(cp(0x0661) + cp(0x0662) + "-AB-34", true),
                // KELVIN SIGN is a case variant of "k"
                Arguments.of(cp(0x212A) + "A-12-CD", true),
                // invalid formats
                Arguments.of("ABCD-12-CD", false),
                Arguments.of("A1-12-CD", false),
                Arguments.of("AB-1234-C", false),
                Arguments.of("AB-12", false),
                Arguments.of("", false),
                Arguments.of(" AB-12-CD", false),
                Arguments.of("AB-12-CD ", false),
                Arguments.of(cp(0x00C4) + "B-12-CD", false),
                Arguments.of("AB_12_CD", false));
    }

    @ParameterizedTest
    @MethodSource("licenseNumbers")
    void isValidLicenseNumber_ReturnsExpectedResult(String licenseNumber, boolean expected) {
        assertThat(VehiclesController.isValidLicenseNumber(licenseNumber)).isEqualTo(expected);
    }

    /**
     * Pins Java's Unicode case folding: it treats LATIN SMALL LETTER LONG S, LATIN SMALL LETTER DOTLESS I
     * and LATIN CAPITAL LETTER I WITH DOT ABOVE as case variants of s/i, so they match {@code [a-z]}.
     */
    @Test
    void isValidLicenseNumber_SpecialCaseFoldingLetters_AreAccepted() {
        assertThat(VehiclesController.isValidLicenseNumber(cp(0x017F) + "A-12-CD")).isTrue();
        assertThat(VehiclesController.isValidLicenseNumber(cp(0x0131) + "A-12-CD")).isTrue();
        assertThat(VehiclesController.isValidLicenseNumber(cp(0x0130) + "A-12-CD")).isTrue();
    }

    @Test
    void isValidLicenseNumber_Null_Throws() {
        // A missing license number throws (an unhandled 500 in the API).
        assertThatThrownBy(() -> VehiclesController.isValidLicenseNumber(null))
                .isInstanceOf(NullPointerException.class);
    }

    private static String cp(int codePoint) {
        return Character.toString(codePoint);
    }
}
