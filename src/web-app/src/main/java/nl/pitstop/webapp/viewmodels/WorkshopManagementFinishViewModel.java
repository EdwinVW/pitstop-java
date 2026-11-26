package nl.pitstop.webapp.viewmodels;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.NotNull;
import nl.pitstop.webapp.validation.Display;

/**
 * Model of the "finish maintenance job" form; bound from {@code ActualStartTime}, {@code ActualEndTime},
 * {@code Notes} and the hidden {@code Date} and {@code Id}.
 *
 * <p>The actual times are nullable and not required, so an empty field passes validation (see the controller
 * for what happens next). {@code Id} and {@code Date} keep their defaults when not posted, without an error.
 * See {@link WorkshopManagementNewViewModel} for the defaults and the date and time formats.
 */
public class WorkshopManagementFinishViewModel {

    @NotNull(message = "The value '' is invalid.")
    private UUID id = WorkshopManagementNewViewModel.EMPTY_UUID;

    @DateTimeFormat(pattern = WorkshopManagementNewViewModel.DATE_FORMAT)
    @NotNull(message = "The value '' is invalid.")
    private LocalDateTime date = WorkshopManagementNewViewModel.MIN_DATE_TIME;

    @DateTimeFormat(pattern = WorkshopManagementNewViewModel.TIME_FORMAT)
    @Display(name = "Started at")
    private LocalTime actualStartTime;

    @DateTimeFormat(pattern = WorkshopManagementNewViewModel.TIME_FORMAT)
    @Display(name = "Completed at")
    private LocalTime actualEndTime;

    private String notes;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public void setDate(LocalDateTime date) {
        this.date = date;
    }

    public LocalTime getActualStartTime() {
        return actualStartTime;
    }

    public void setActualStartTime(LocalTime actualStartTime) {
        this.actualStartTime = actualStartTime;
    }

    public LocalTime getActualEndTime() {
        return actualEndTime;
    }

    public void setActualEndTime(LocalTime actualEndTime) {
        this.actualEndTime = actualEndTime;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
