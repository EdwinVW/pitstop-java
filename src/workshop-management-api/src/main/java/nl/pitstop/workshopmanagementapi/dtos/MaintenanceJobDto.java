package nl.pitstop.workshopmanagementapi.dtos;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.workshopmanagementapi.domain.entities.MaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.Timeslot;

/**
 * A maintenance job in the API responses; the component order is the property order in the JSON.
 *
 * @param actualStartTime {@code null} until the job is finished
 * @param actualEndTime   {@code null} until the job is finished
 * @param notes           {@code null} until the job is finished
 * @param status          {@code "Planned"} or {@code "Completed"}, derived from the actual times
 */
public record MaintenanceJobDto(UUID id, LocalDateTime startTime, LocalDateTime endTime, VehicleDto vehicle,
        CustomerDto customer, String description, LocalDateTime actualStartTime, LocalDateTime actualEndTime,
        String notes, String status) {

    /** Maps a maintenance job of the domain onto the DTO. */
    public static MaintenanceJobDto createFrom(MaintenanceJob source) {
        Timeslot actualTimeslot = source.getActualTimeslot();
        LocalDateTime actualStartTime = (actualTimeslot == null) ? null : actualTimeslot.startTime();
        LocalDateTime actualEndTime = (actualTimeslot == null) ? null : actualTimeslot.endTime();
        String status = (actualStartTime == null && actualEndTime == null) ? "Planned" : "Completed";
        return new MaintenanceJobDto(
                source.getId(),
                source.getPlannedTimeslot().startTime(),
                source.getPlannedTimeslot().endTime(),
                VehicleDto.createFrom(source.getVehicle()),
                CustomerDto.createFrom(source.getCustomer()),
                source.getDescription(),
                actualStartTime,
                actualEndTime,
                source.getNotes(),
                status);
    }
}
