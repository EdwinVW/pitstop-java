package nl.pitstop.notificationservice.testutils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Centralized random test-data generators for primitive values.
 * Keeps domain-specific builders (in each test project) free from hardcoded defaults.
 *
 * <p>Every service that needs it has its own
 * copy, so the services' builds stay independent (see docs/conventions.md, "Testing").
 */
public final class TestDataPrimitives {

    private static final String VALID_LICENSE_NUMBER_CHARS = "DFGHJKLNPRSTXYZ";

    private static final List<String> FIRST_NAMES =
            List.of("Jan", "Piet", "Klaas", "Maria", "Sophie", "Erik", "Anna", "Henk", "Lisa", "Tom");
    private static final List<String> LAST_NAMES =
            List.of("de Vries", "Jansen", "Bakker", "Visser", "Smit", "Mulder", "Bos", "De Groot", "Peters", "Hendriks");
    private static final List<String> STREETS =
            List.of("Kerkstraat", "Dorpsstraat", "Hoofdstraat", "Molenweg", "Schoolstraat", "Stationsweg", "Nieuwstraat", "Parallelweg");
    private static final List<String> CITIES =
            List.of("Amsterdam", "Rotterdam", "Utrecht", "Den Haag", "Eindhoven", "Groningen", "Tilburg", "Almere");
    // Brand and model are paired so generated vehicles are always realistic combinations.
    private static final List<CarType> CAR_TYPES = List.of(
            new CarType("Volkswagen", "Tiguan"),
            new CarType("Toyota", "Corolla"),
            new CarType("BMW", "3 Serie"),
            new CarType("Mercedes", "A-Klasse"),
            new CarType("Peugeot", "308"),
            new CarType("Renault", "Clio"),
            new CarType("Ford", "Focus"),
            new CarType("Opel", "Astra"));

    /** Pairs a vehicle brand with a model so generated test data is always realistic. */
    public record CarType(String brand, String model) {
    }

    /** A start and an end time. */
    public record Timeslot(LocalDateTime start, LocalDateTime end) {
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
        return random().nextInt(1000, 9999) + " " + (char) ('A' + random().nextInt(26)) + (char) ('A' + random().nextInt(26));
    }

    public static String randomCity() {
        return pick(CITIES);
    }

    public static String randomPhoneNumber() {
        return "+316" + random().nextInt(10000000, 99999999);
    }

    /** A random e-mail address. */
    public static String randomEmailAddress() {
        return randomEmailAddress(null);
    }

    /** An e-mail address derived from the name when provided, otherwise a random one. */
    public static String randomEmailAddress(String name) {
        String localPart = name != null
                ? name.toLowerCase().replace(" ", ".")
                : "user" + random().nextInt(1000, 9999);
        return localPart + "@example.com";
    }

    public static String randomGuid() {
        return UUID.randomUUID().toString();
    }

    public static CarType randomCar() {
        return CAR_TYPES.get(random().nextInt(CAR_TYPES.size()));
    }

    public static String randomDescription() {
        return "Maintenance job " + random().nextInt(1000, 9999);
    }

    /**
     * A business-hours timeslot on today's date: start between 08:00 and 14:00, end 2-4 hours later.
     */
    public static Timeslot randomTimeslot() {
        int startHour = random().nextInt(8, 15);
        int duration = random().nextInt(2, 5);
        LocalDateTime today = LocalDate.now().atStartOfDay();
        return new Timeslot(today.plusHours(startHour), today.plusHours(startHour + duration));
    }

    /** Generate a random Dutch license-plate number. */
    public static String generateRandomLicenseNumber() {
        int type = random().nextInt(1, 9);
        String licenseNumber = null;
        switch (type) {
            case 1 -> // 99-AA-99
                    licenseNumber = String.format("%02d-%s-%02d", random().nextInt(1, 99), generateRandomCharacters(2), random().nextInt(1, 99));
            case 2 -> // AA-99-AA
                    licenseNumber = String.format("%s-%02d-%s", generateRandomCharacters(2), random().nextInt(1, 99), generateRandomCharacters(2));
            case 3 -> // AA-AA-99
                    licenseNumber = String.format("%s-%s-%02d", generateRandomCharacters(2), generateRandomCharacters(2), random().nextInt(1, 99));
            case 4 -> // 99-AA-AA
                    licenseNumber = String.format("%02d-%s-%s", random().nextInt(1, 99), generateRandomCharacters(2), generateRandomCharacters(2));
            case 5 -> // 99-AAA-9
                    licenseNumber = String.format("%02d-%s-%d", random().nextInt(1, 99), generateRandomCharacters(3), random().nextInt(1, 10));
            case 6 -> // 9-AAA-99
                    licenseNumber = String.format("%d-%s-%02d", random().nextInt(1, 9), generateRandomCharacters(3), random().nextInt(1, 10));
            case 7 -> // AA-999-A
                    licenseNumber = String.format("%s-%03d-%s", generateRandomCharacters(2), random().nextInt(1, 999), generateRandomCharacters(1));
            case 8 -> // A-999-AA
                    licenseNumber = String.format("%s-%03d-%s", generateRandomCharacters(1), random().nextInt(1, 999), generateRandomCharacters(2));
            default -> {
                // unreachable: type is 1..8
            }
        }

        return licenseNumber;
    }

    private static String pick(List<String> items) {
        return items.get(random().nextInt(items.size()));
    }

    private static String generateRandomCharacters(int amount) {
        char[] chars = new char[amount];
        for (int i = 0; i < amount; i++) {
            // Length - 1 as the exclusive upper bound, so the last character ('Z') is never picked.
            // Harmless for test data.
            chars[i] = VALID_LICENSE_NUMBER_CHARS.charAt(random().nextInt(VALID_LICENSE_NUMBER_CHARS.length() - 1));
        }
        return new String(chars);
    }

    // ThreadLocalRandom instead of one shared java.util.Random: same semantics (nextInt(min, max) has an
    // exclusive upper bound), and safe if tests ever run in parallel.
    private static ThreadLocalRandom random() {
        return ThreadLocalRandom.current();
    }
}
