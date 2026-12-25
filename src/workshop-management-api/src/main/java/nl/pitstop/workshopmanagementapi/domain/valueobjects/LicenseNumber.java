package nl.pitstop.workshopmanagementapi.domain.valueobjects;

import java.util.Locale;
import java.util.regex.Pattern;

import nl.pitstop.workshopmanagementapi.domain.core.ValueObject;
import nl.pitstop.workshopmanagementapi.domain.exceptions.InvalidValueException;

/**
 * The license number of a vehicle, e.g. {@code AB-123-C}: three groups of 1-3 digits or 1-3 letters,
 * separated by dashes (case-insensitive).
 *
 * <p>The format check is case-insensitive, so the value is normalized to upper case: {@code ab-12-cd} and
 * {@code AB-12-CD} are the same license number (record equality), and the events, the read models downstream and
 * the database lookups (PostgreSQL compares case-sensitively) all see one spelling.
 *
 * @param value the license number, normalized to upper case
 */
public record LicenseNumber(String value) implements ValueObject {

    private static final String NUMBER_PATTERN = "^((\\d{1,3}|[a-z]{1,3})-){2}(\\d{1,3}|[a-z]{1,3})$";

    // The flags (the same as in the VehicleManagementAPI's check, known issue):
    // - CASE_INSENSITIVE: lowercase letters are accepted too;
    // - UNICODE_CHARACTER_CLASS: \d matches every Unicode decimal digit (\p{Nd}), not only [0-9]
    //   (this flag also turns on Unicode-aware case folding);
    // - UNIX_LINES: $ also matches before a final "\n", but not before any other line terminator
    //   (without it, $ would also match before a final "\r", "\u0085", " " or " ").
    private static final Pattern PATTERN = Pattern.compile(NUMBER_PATTERN,
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS | Pattern.UNIX_LINES);

    /** Validates the value; a record cannot be created with an invalid license number. */
    public LicenseNumber {
        // find() is enough, because the pattern is anchored. A null value throws a NullPointerException.
        if (!PATTERN.matcher(value).find()) {
            throw new InvalidValueException(
                    "The specified license-number '%s' is not in the correct format.".formatted(value));
        }
        // Locale.ROOT: the same result on every machine (no locale-specific rules such as the Turkish dotless i).
        value = value.toUpperCase(Locale.ROOT);
    }

    /**
     * Creates a license number (equivalent to the constructor).
     *
     * @throws InvalidValueException when the value is not in the correct format
     */
    public static LicenseNumber create(String value) {
        return new LicenseNumber(value);
    }
}
