package nl.pitstop.webapp.commands;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Command;
import nl.pitstop.webapp.viewmodels.VehicleManagementNewViewModel;

/**
 * Body of {@code POST /api/vehicles} (VehicleManagementAPI).
 * Wire format: {@code contracts/samples/commands/RegisterVehicle.json}.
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

    /** Creates the command from the form: the owner is the customer selected in the form. */
    public static RegisterVehicle createFrom(VehicleManagementNewViewModel source) {
        return new RegisterVehicle(
                UUID.randomUUID(),
                source.getVehicle().getLicenseNumber(),
                source.getVehicle().getBrand(),
                source.getVehicle().getType(),
                source.getSelectedCustomerId());
    }
}
