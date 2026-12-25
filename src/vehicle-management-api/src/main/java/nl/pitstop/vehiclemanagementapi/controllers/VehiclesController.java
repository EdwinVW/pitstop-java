package nl.pitstop.vehiclemanagementapi.controllers;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import io.swagger.v3.oas.annotations.tags.Tag;
import nl.pitstop.infrastructure.messaging.MessagePublisher;
import nl.pitstop.vehiclemanagementapi.commands.RegisterVehicle;
import nl.pitstop.vehiclemanagementapi.dataaccess.VehicleRepository;
import nl.pitstop.vehiclemanagementapi.events.VehicleRegistered;
import nl.pitstop.vehiclemanagementapi.model.Vehicle;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST API for vehicles.
 *
 * <p>Spring matches routes case-sensitively, so the lowercase route the WebApp calls is mapped.
 * The {@code Location} header is lowercase too ({@code /api/vehicles/{licenseNumber}}).
 */
@RestController
@RequestMapping("/api/vehicles")
// Groups the operations under "Vehicles" in the Swagger UI; springdoc would use "vehicles-controller".
@Tag(name = "Vehicles")
public class VehiclesController {

    // The same pattern as the WorkshopManagementAPI's LicenseNumber.
    private static final String NUMBER_PATTERN = "^((\\d{1,3}|[a-z]{1,3})-){2}(\\d{1,3}|[a-z]{1,3})$";

    // Known issue: the check is more lenient than the format suggests. The flags:
    // - CASE_INSENSITIVE: lowercase letters are accepted too;
    // - UNICODE_CHARACTER_CLASS: \d matches every Unicode decimal digit (\p{Nd}), not only [0-9]
    //   (this flag also turns on Unicode-aware case folding);
    // - UNIX_LINES: $ also matches before a final "\n", but not before any other line terminator
    //   (without it, $ would also match before a final "\r", U+0085, U+2028 or U+2029).
    private static final Pattern LICENSE_NUMBER = Pattern.compile(NUMBER_PATTERN,
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS | Pattern.UNIX_LINES);

    private final VehicleRepository vehicleRepository;
    private final MessagePublisher messagePublisher;

    public VehiclesController(VehicleRepository vehicleRepository, MessagePublisher messagePublisher) {
        this.vehicleRepository = vehicleRepository;
        this.messagePublisher = messagePublisher;
    }

    @GetMapping
    public ResponseEntity<List<Vehicle>> getAll() {
        return ResponseEntity.ok(vehicleRepository.findAll());
    }

    @GetMapping("/{licenseNumber}")
    public ResponseEntity<Vehicle> getByLicenseNumber(@PathVariable String licenseNumber) {
        // PostgreSQL compares case-sensitively, and license numbers are stored in upper case (see register), so the
        // requested value is upper-cased too: "ab-123-c" finds "AB-123-C" (see VehicleRepository.findByLicenseNumber
        // for why not findById).
        return vehicleRepository.findByLicenseNumber(normalizeLicenseNumber(licenseNumber))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Registers a vehicle. Returns 201 with the vehicle, 400 with a plain-text message when the license
     * number has the wrong format (or 400 without a body when the body cannot be read), and 500 when the
     * vehicle cannot be stored (e.g. a duplicate license number).
     *
     * <p>The license number is stored, published and returned in upper case (see
     * {@link #normalizeLicenseNumber}); the 400 message shows the value as sent.
     *
     * <p>The return type is {@code ResponseEntity<?>} because the body is either a {@link Vehicle} or the
     * error text.
     */
    @PostMapping
    public ResponseEntity<?> register(@RequestBody RegisterVehicle command) {
        // RegisterVehicle has no validation annotations: a body that cannot be read (missing, malformed
        // JSON, wrong types) never reaches this method, see handleUnreadableBody() below. The license-number
        // format is a hand-written check in the action itself: no Bean Validation.
        try {
            // check invariants
            // A missing licenseNumber (null) throws a NullPointerException here: an unhandled 500
            // (known issue).
            if (!isValidLicenseNumber(command.licenseNumber())) {
                // Note "was not" (the WorkshopManagementAPI says "is not"). Spring writes a String body as
                // text/plain.
                return ResponseEntity.badRequest().body("The specified license-number '%s' was not in the correct format."
                        .formatted(command.licenseNumber()));
            }

            // normalize: from here on, only the upper-case license number is used (entity, event, Location)
            RegisterVehicle normalizedCommand = withNormalizedLicenseNumber(command);

            // insert vehicle
            Vehicle vehicle = Vehicle.createFrom(normalizedCommand);
            // saveAndFlush, so the INSERT (and a primary-key violation) happens here, inside the try;
            // see Vehicle.isNew() for why this always inserts.
            vehicleRepository.saveAndFlush(vehicle);

            // send event
            // Known issue: the event is published after the save without an outbox, so a failing
            // publish leaves a stored vehicle without an event and returns 500 (a dual write).
            VehicleRegistered event = VehicleRegistered.createFrom(normalizedCommand);
            messagePublisher.publishMessage(event.messageType(), event, "");

            // return result: 201 with the absolute URL of the new vehicle (as CreatedAtRoute does)
            URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                    .path("/{licenseNumber}")
                    .buildAndExpand(vehicle.getLicenseNumber())
                    .toUri();
            return ResponseEntity.created(location).body(vehicle);
        } catch (DataAccessException ex) {
            // Any error while saving (e.g. a duplicate license number).
            // It returns an empty 500. The database error itself is logged by Hibernate.
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * An unreadable body (missing, malformed JSON, a non-UUID {@code messageId}, ...) returns 400 with an
     * empty body, instead of Spring Boot's default JSON error body.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Void> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().build();
    }

    /**
     * The license-number check of the register action. {@code find()} is enough, because the pattern is
     * anchored. Package-private for the regex tests.
     */
    static boolean isValidLicenseNumber(String licenseNumber) {
        return LICENSE_NUMBER.matcher(licenseNumber).find();
    }

    /**
     * The license number in upper case. PostgreSQL compares strings case-sensitively, so license numbers are
     * normalized before they are stored and looked up: a lookup in any case finds the vehicle, and the downstream
     * services receive the same value in the {@code VehicleRegistered} event. {@code Locale.ROOT}, so the
     * result doesn't depend on the server's locale (e.g. the Turkish dotless i).
     */
    static String normalizeLicenseNumber(String licenseNumber) {
        return licenseNumber.toUpperCase(Locale.ROOT);
    }

    /** The same command, with the license number normalized (see {@link #normalizeLicenseNumber}). */
    private static RegisterVehicle withNormalizedLicenseNumber(RegisterVehicle command) {
        return new RegisterVehicle(command.messageId(), command.messageType(),
                normalizeLicenseNumber(command.licenseNumber()), command.brand(), command.type(), command.ownerId());
    }
}
