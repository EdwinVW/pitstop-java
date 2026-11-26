package nl.pitstop.workshopmanagementapi.dtos;

import java.time.LocalDateTime;
import java.util.List;

import nl.pitstop.workshopmanagementapi.domain.entities.WorkshopPlanning;

/**
 * The planning of a day in the API responses.
 *
 * @param date the planning date at midnight: a date-time on the wire
 *             ({@code "2026-11-26T00:00:00"})
 */
public record WorkshopPlanningDto(LocalDateTime date, List<MaintenanceJobDto> jobs) {

    /** Maps a workshop planning of the domain onto the DTO. */
    public static WorkshopPlanningDto createFrom(WorkshopPlanning source) {
        return new WorkshopPlanningDto(
                source.getId().toLocalDate().atStartOfDay(),
                source.getJobs().stream().map(MaintenanceJobDto::createFrom).toList());
    }
}
