package nl.pitstop.workshopmanagementapi.controllers;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.UUID;

import io.swagger.v3.oas.annotations.tags.Tag;
import nl.pitstop.workshopmanagementapi.commandhandlers.FinishMaintenanceJobCommandHandler;
import nl.pitstop.workshopmanagementapi.commandhandlers.PlanMaintenanceJobCommandHandler;
import nl.pitstop.workshopmanagementapi.commands.FinishMaintenanceJob;
import nl.pitstop.workshopmanagementapi.commands.PlanMaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.MaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.WorkshopPlanning;
import nl.pitstop.workshopmanagementapi.domain.exceptions.BusinessRuleViolationException;
import nl.pitstop.workshopmanagementapi.domain.exceptions.MaintenanceJobNotFoundException;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.WorkshopPlanningId;
import nl.pitstop.workshopmanagementapi.dtos.BusinessRuleViolation;
import nl.pitstop.workshopmanagementapi.dtos.MaintenanceJobDto;
import nl.pitstop.workshopmanagementapi.dtos.WorkshopPlanningDto;
import nl.pitstop.workshopmanagementapi.repositories.ConcurrencyException;
import nl.pitstop.workshopmanagementapi.repositories.EventSourceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST API for the workshop planning.
 *
 * <p>Status codes and bodies:
 * <ul>
 *   <li>Plan: 201 + {@code Location} + the planning; 409 {@code {"errorMessage": ...}} on a business-rule
 *       violation; 500 (empty) on a concurrency conflict; 400 (empty) on an invalid route value or body.</li>
 *   <li>Finish: 200 (empty); 404 (empty) when there is no planning for the date or no such job in it; 409
 *       {@code {"errorMessage": ...}} when the job is already finished; 500 (empty) on a concurrency conflict;
 *       400 (empty) on an invalid route value or body.</li>
 *   <li>Other exceptions (e.g. an {@code InvalidValueException} for a start-time after the end-time) are not
 *       handled: 500 with Spring Boot's default error body.</li>
 * </ul>
 *
 * <p>Binding: the planning date is bound as a string and parsed by {@link #parsePlanningDate}, so an invalid date
 * can be handled per action (400, or a planning lookup for {@code 0001-01-01} in {@link #getByDate}). An unreadable
 * body or a route {@code jobId} that is not a UUID is a 400 with an empty body (the exception handlers at the end).
 *
 * <p>Spring matches routes case-sensitively, so the lowercase route the WebApp calls is mapped.
 */
@RestController
@RequestMapping("/api/workshopplanning")
// Groups the operations under "WorkshopPlanning" in the Swagger UI; springdoc would use "workshop-planning-controller".
@Tag(name = "WorkshopPlanning")
public class WorkshopPlanningController {

    private static final Logger log = LoggerFactory.getLogger(WorkshopPlanningController.class);

    /** The date used for a route date that could not be parsed (see {@link #getByDate}). */
    static final LocalDate MIN_DATE = LocalDate.of(1, 1, 1);

    private static final String CONCURRENCY_ERROR_MESSAGE = "Unable to save changes. " +
            "Try again, and if the problem persists " +
            "see your system administrator.";

    private final EventSourceRepository<WorkshopPlanning> planningRepository;
    private final PlanMaintenanceJobCommandHandler planMaintenanceJobCommandHandler;
    private final FinishMaintenanceJobCommandHandler finishMaintenanceJobCommandHandler;

    public WorkshopPlanningController(EventSourceRepository<WorkshopPlanning> planningRepository,
            PlanMaintenanceJobCommandHandler planMaintenanceJobCommandHandler,
            FinishMaintenanceJobCommandHandler finishMaintenanceJobCommandHandler) {
        this.planningRepository = planningRepository;
        this.planMaintenanceJobCommandHandler = planMaintenanceJobCommandHandler;
        this.finishMaintenanceJobCommandHandler = finishMaintenanceJobCommandHandler;
    }

    @GetMapping("/{planningDate}")
    public ResponseEntity<WorkshopPlanningDto> getByDate(@PathVariable String planningDate) {
        try {
            // Known issue (Q46): this action does not reject a date that cannot be parsed: it looks up the
            // planning of 0001-01-01 instead (normally a 404), not a 400.
            LocalDate date = parsePlanningDate(planningDate);
            WorkshopPlanningId aggregateId = WorkshopPlanningId.create((date == null) ? MIN_DATE : date);
            WorkshopPlanning planning = planningRepository.getById(aggregateId.value());
            if (planning == null) {
                return ResponseEntity.notFound().build();
            }

            return ResponseEntity.ok(WorkshopPlanningDto.createFrom(planning));
        } catch (RuntimeException ex) {
            log.error(ex.toString(), ex);
            throw ex;
        }
    }

    @GetMapping("/{planningDate}/jobs/{jobId}")
    public ResponseEntity<MaintenanceJobDto> getMaintenanceJob(@PathVariable String planningDate,
            @PathVariable UUID jobId) {
        // ModelState.IsValid: the date must be valid (an invalid jobId never gets here, see the exception handlers)
        LocalDate date = parsePlanningDate(planningDate);
        if (date != null) {
            try {
                // get planning
                WorkshopPlanningId aggregateId = WorkshopPlanningId.create(date);
                WorkshopPlanning planning = planningRepository.getById(aggregateId.value());
                if (planning == null || planning.getJobs() == null) {
                    return ResponseEntity.notFound().build();
                }
                // get job
                MaintenanceJob job = planning.getJobs().stream()
                        .filter(j -> j.getId().equals(jobId))
                        .findFirst()
                        .orElse(null);
                if (job == null) {
                    return ResponseEntity.notFound().build();
                }
                return ResponseEntity.ok(MaintenanceJobDto.createFrom(job));
            } catch (RuntimeException ex) {
                log.error(ex.toString(), ex);
                throw ex;
            }
        }
        return ResponseEntity.badRequest().build();
    }

    @PostMapping("/{planningDate}/jobs")
    public ResponseEntity<Object> planMaintenanceJob(@PathVariable String planningDate,
            @RequestBody PlanMaintenanceJob command) {
        try {
            // ModelState.IsValid: the date must be valid (an unreadable body never gets here)
            LocalDate date = parsePlanningDate(planningDate);
            if (date != null) {
                try {
                    // handle command
                    WorkshopPlanning planning = planMaintenanceJobCommandHandler.handleCommand(date, command);

                    // handle result
                    if (planning == null) {
                        return ResponseEntity.notFound().build();
                    }

                    // return result
                    return ResponseEntity.created(locationOf(planning)).body(WorkshopPlanningDto.createFrom(planning));
                } catch (BusinessRuleViolationException ex) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).body(new BusinessRuleViolation(ex.getMessage()));
                }
            }
            return ResponseEntity.badRequest().build();
        } catch (ConcurrencyException ex) {
            // The 500 has an empty body.
            log.error(CONCURRENCY_ERROR_MESSAGE);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PutMapping("/{planningDate}/jobs/{jobId}/finish")
    public ResponseEntity<Object> finishMaintenanceJob(@PathVariable String planningDate, @PathVariable UUID jobId,
            @RequestBody FinishMaintenanceJob command) {
        try {
            // ModelState.IsValid: the date must be valid (an invalid jobId or body never gets here)
            LocalDate date = parsePlanningDate(planningDate);
            if (date != null) {
                try {
                    // handle command
                    // Known issue (Q23): the route jobId is bound (and must be a UUID), but the job to finish is
                    // the one in the body (command.jobId()).
                    WorkshopPlanning planning = finishMaintenanceJobCommandHandler.handleCommand(date, command);

                    // handle result
                    if (planning == null) {
                        return ResponseEntity.notFound().build();
                    }

                    // return result
                    return ResponseEntity.ok().build();
                } catch (MaintenanceJobNotFoundException ex) {
                    // Empty body, like the 404 for a missing planning.
                    return ResponseEntity.notFound().build();
                } catch (BusinessRuleViolationException ex) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).body(new BusinessRuleViolation(ex.getMessage()));
                }
            }
            return ResponseEntity.badRequest().build();
        } catch (ConcurrencyException ex) {
            // The 500 has an empty body.
            log.error(CONCURRENCY_ERROR_MESSAGE);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * The {@code Location} of a planned job.
     *
     * <p>Known issue (Q38): the route value is the type name of the {@code WorkshopPlanningId}
     * ({@code getClass().getName()}), not the date:
     * {@code Location: http://<host>/api/workshopplanning/nl.pitstop.workshopmanagementapi.domain.valueobjects.WorkshopPlanningId}.
     */
    private static URI locationOf(WorkshopPlanning planning) {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/workshopplanning/{planningDate}")
                .buildAndExpand(planning.getId().getClass().getName())
                .toUri();
    }

    /**
     * Parses the planning date of the route: an ISO date ({@code 2026-11-26}), or an ISO date-time whose time is
     * ignored ({@code 2026-11-26T10:00}; the planning id is the date only). Other notations, such as
     * {@code 11-26-2026}, are invalid.
     *
     * @return the date, or {@code null} when the value is not a valid date
     */
    static LocalDate parsePlanningDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            // not a plain date; try a date-time below
        }
        try {
            return LocalDateTime.parse(value).toLocalDate();
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    /**
     * An unreadable body (missing, {@code null}, malformed JSON, a value of the wrong type such as a non-UUID
     * {@code jobId}) returns 400 with an empty body, instead of Spring Boot's default JSON error body.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Void> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().build();
    }

    /**
     * A route {@code jobId} that is not a UUID returns 400 with an empty body.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Void> handleInvalidRouteValue(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.badRequest().build();
    }
}
