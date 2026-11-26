package nl.pitstop.workshopmanagementapi.testutils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Centralized random test-data generators for primitive values.
 * Keeps domain-specific builders (in each test project) free from hardcoded defaults.
 *
 * <p>Every service that needs it keeps its own copy (see {@code docs/conventions.md}, "Testing"). The
 * {@code TimeRange} and {@code CarType} records are nested here, so the copy stays a single file.
 * {@code ThreadLocalRandom.nextInt(min, max)} excludes {@code max}.
 */
public final class TestDataPrimitives {

    private static final String VALID_LICENSE_NUMBER_CHARS = "DFGHJKLNPRSTXYZ";

    private static final String[] FIRST_NAMES =
            {"Jan", "Piet", "Klaas", "Maria", "Sophie", "Erik", "Anna", "Henk", "Lisa", "Tom"};
    private static final String[] LAST_NAMES =
            {"de Vries", "Jansen", "Bakker", "Visser", "Smit", "Mulder", "Bos", "De Groot", "Peters", "Hendriks"};
    private static final String[] STREETS =
            {"Kerkstraat", "Dorpsstraat", "Hoofdstraat", "Molenweg", "Schoolstraat", "Stationsweg", "Nieuwstraat",
                    "Parallelweg"};
    private static final String[] CITIES =
            {"Amsterdam", "Rotterdam", "Utrecht", "Den Haag", "Eindhoven", "Groningen", "Tilburg", "Almere"};
    // Brand and model are paired so generated vehicles are always realistic combinations.
    private static final CarType[] CAR_TYPES = {
            new CarType("Volkswagen", "Tiguan"),
            new CarType("Toyota", "Corolla"),
            new CarType("BMW", "3 Serie"),
            new CarType("Mercedes", "A-Klasse"),
            new CarType("Peugeot", "308"),
            new CarType("Renault", "Clio"),
            new CarType("Ford", "Focus"),
            new CarType("Opel", "Astra"),
    };

    /** Pairs a vehicle brand with a model so generated test data is always realistic. */
    public record CarType(String brand, String model) {
    }

    /** A start and an end time. */
    public record TimeRange(LocalDateTime start, LocalDateTime end) {
    }

    private TestDataPrimitives() {
    }

    public static String randomName() {
        return pick(FIRST_NAMES) + " " + pick(LAST_NAMES);
    }

    public static String randomAddress() {
        return pick(STREETS) + " " + random().nextInt(1, 200);
    }

    public static String randomPostalCode() {
        return "%d %c%c".formatted(random().nextInt(1000, 9999),
                (char) ('A' + random().nextInt(26)), (char) ('A' + random().nextInt(26)));
    }

    public static String randomCity() {
        return pick(CITIES);
    }

    public static String randomPhoneNumber() {
        return "+316" + random().nextInt(10000000, 99999999);
    }

    public static String randomEmailAddress() {
        return randomEmailAddress(null);
    }

    public static String randomEmailAddress(String name) {
        // Derive from name when provided, otherwise generate a random one
        String localPart = (name != null)
                ? name.toLowerCase(Locale.ROOT).replace(" ", ".")
                : "user" + random().nextInt(1000, 9999);
        return localPart + "@example.com";
    }

    /** A random UUID as a string, with dashes. */
    public static String randomGuid() {
        return UUID.randomUUID().toString();
    }

    public static CarType randomCar() {
        return CAR_TYPES[random().nextInt(CAR_TYPES.length)];
    }

    public static String randomDescription() {
        return "Maintenance job " + random().nextInt(1000, 9999);
    }

    /**
     * Returns a timeslot during business hours on today's date.
     * The start is between 08:00 and 14:00, the end is 2-4 hours later.
     */
    public static TimeRange randomTimeslot() {
        int startHour = random().nextInt(8, 15);
        int duration = random().nextInt(2, 5);
        LocalDateTime today = LocalDate.now().atStartOfDay();
        return new TimeRange(today.plusHours(startHour), today.plusHours(startHour + duration));
    }

    /** Generate random Dutch license-plate number. */
    public static String generateRandomLicenseNumber() {
        int type = random().nextInt(1, 9);
        // Zero-padded numbers: %02d and %03d.
        return switch (type) {
            case 1 -> // 99-AA-99
                    "%02d-%s-%02d".formatted(random().nextInt(1, 99), generateRandomCharacters(2), random().nextInt(1, 99));
            case 2 -> // AA-99-AA
                    "%s-%02d-%s".formatted(generateRandomCharacters(2), random().nextInt(1, 99), generateRandomCharacters(2));
            case 3 -> // AA-AA-99
                    "%s-%s-%02d".formatted(generateRandomCharacters(2), generateRandomCharacters(2), random().nextInt(1, 99));
            case 4 -> // 99-AA-AA
                    "%02d-%s-%s".formatted(random().nextInt(1, 99), generateRandomCharacters(2), generateRandomCharacters(2));
            case 5 -> // 99-AAA-9
                    "%02d-%s-%d".formatted(random().nextInt(1, 99), generateRandomCharacters(3), random().nextInt(1, 10));
            case 6 -> // 9-AAA-99
                    "%d-%s-%02d".formatted(random().nextInt(1, 9), generateRandomCharacters(3), random().nextInt(1, 10));
            case 7 -> // AA-999-A
                    "%s-%03d-%s".formatted(generateRandomCharacters(2), random().nextInt(1, 999), generateRandomCharacters(1));
            case 8 -> // A-999-AA
                    "%s-%03d-%s".formatted(generateRandomCharacters(1), random().nextInt(1, 999), generateRandomCharacters(2));
            default -> null; // unreachable
        };
    }

    private static String pick(String[] items) {
        return items[random().nextInt(items.length)];
    }

    private static String generateRandomCharacters(int amount) {
        char[] chars = new char[amount];
        for (int i = 0; i < amount; i++) {
            // "length - 1" means the last character ('Z') is never picked. Harmless for test data.
            chars[i] = VALID_LICENSE_NUMBER_CHARS.charAt(random().nextInt(VALID_LICENSE_NUMBER_CHARS.length() - 1));
        }
        return new String(chars);
    }

    private static ThreadLocalRandom random() {
        return ThreadLocalRandom.current();
    }
}
