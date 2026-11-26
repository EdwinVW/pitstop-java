package nl.pitstop.vehiclemanagementapi.events;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;
import nl.pitstop.vehiclemanagementapi.commands.RegisterVehicle;

/**
 * Published after a vehicle was registered.
 * Wire format: {@code contracts/samples/VehicleRegistered.json}.
 */
public record VehicleRegistered(
        UUID messageId,
        String messageType,
        String licenseNumber,
        String brand,
        String type,
        String ownerId) implements Event {

    /** Convenience constructor that fills {@code messageType} with the class name. */
    public VehicleRegistered(UUID messageId, String licenseNumber, String brand, String type, String ownerId) {
        this(messageId, VehicleRegistered.class.getSimpleName(), licenseNumber, brand, type, ownerId);
    }

    /**
     * Creates the event from the command: the event gets a new message id; all other fields are copied
     * from the command (not from the stored entity).
     */
    public static VehicleRegistered createFrom(RegisterVehicle command) {
        return new VehicleRegistered(
                UUID.randomUUID(),
                command.licenseNumber(),
                command.brand(),
                command.type(),
                command.ownerId());
    }
}
