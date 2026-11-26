package nl.pitstop.webapp.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The rule of {@code EmailAddressValidator}: one '@', not first or last, no CR/LF; null is valid. */
class EmailAddressValidatorTest {

    private final EmailAddressValidator validator = new EmailAddressValidator();

    @ParameterizedTest
    @CsvSource({
            "jan@example.com, true",
            "a@b, true",
            "jan jansen@x, true",      // lenient (Bean Validation's @Email would reject it)
            "no-at-sign, false",
            "@example.com, false",
            "jan@, false",
            "a@b@c, false"})
    void isValid(String value, boolean expected) {
        assertThat(validator.isValid(value, null)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"'a@b\r', false", "'a@b\n', false"})
    void isValid_LineBreaks_AreInvalid(String value, boolean expected) {
        assertThat(validator.isValid(value, null)).isEqualTo(expected);
    }

    @org.junit.jupiter.api.Test
    void isValid_Null_IsValid_RequiredChecksThat() {
        assertThat(validator.isValid(null, null)).isTrue();
    }
}
