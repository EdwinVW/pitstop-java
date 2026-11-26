package nl.pitstop.workshopmanagementeventhandler.events;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

/** Consumed from the VehicleManagementAPI. */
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
}
