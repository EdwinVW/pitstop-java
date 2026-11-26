package nl.pitstop.infrastructure.messaging.testmessages;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

public record VehicleRegistered(UUID messageId, String messageType, String licenseNumber, String brand,
        String type, String ownerId) implements Event {

    public VehicleRegistered(UUID messageId, String licenseNumber, String brand, String type, String ownerId) {
        this(messageId, VehicleRegistered.class.getSimpleName(), licenseNumber, brand, type, ownerId);
    }
}
