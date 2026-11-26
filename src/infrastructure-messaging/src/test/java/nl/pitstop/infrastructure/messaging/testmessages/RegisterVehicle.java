package nl.pitstop.infrastructure.messaging.testmessages;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Command;

public record RegisterVehicle(UUID messageId, String messageType, String licenseNumber, String brand,
        String type, String ownerId) implements Command {

    public RegisterVehicle(UUID messageId, String licenseNumber, String brand, String type, String ownerId) {
        this(messageId, RegisterVehicle.class.getSimpleName(), licenseNumber, brand, type, ownerId);
    }
}
