package nl.pitstop.vehiclemanagementapi.commands;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Command;

/**
 * Command to register a new vehicle; the body of {@code POST /api/vehicles}.
 * Wire format: {@code contracts/samples/commands/RegisterVehicle.json}.
 *
 * <p>The command carries no validation annotations: the license-number format is checked
 * by the controller (see {@code VehiclesController.register}).
 */
public record RegisterVehicle(
        UUID messageId,
        String messageType,
        String licenseNumber,
        String brand,
        String type,
        String ownerId) implements Command {

    /** Convenience constructor that fills {@code messageType} with the class name. */
    public RegisterVehicle(UUID messageId, String licenseNumber, String brand, String type, String ownerId) {
        this(messageId, RegisterVehicle.class.getSimpleName(), licenseNumber, brand, type, ownerId);
    }
}
