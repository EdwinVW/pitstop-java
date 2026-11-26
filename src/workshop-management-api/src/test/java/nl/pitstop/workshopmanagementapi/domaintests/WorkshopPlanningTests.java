package nl.pitstop.workshopmanagementapi.domaintests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import nl.pitstop.workshopmanagementapi.commands.FinishMaintenanceJob;
import nl.pitstop.workshopmanagementapi.commands.PlanMaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.MaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.WorkshopPlanning;
import nl.pitstop.workshopmanagementapi.domain.exceptions.BusinessRuleViolationException;
import nl.pitstop.workshopmanagementapi.events.MaintenanceJobFinished;
import nl.pitstop.workshopmanagementapi.events.MaintenanceJobPlanned;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningCreated;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningEvent;
import nl.pitstop.workshopmanagementapi.testdatabuilders.FinishMaintenanceJobCommandBuilder;
import nl.pitstop.workshopmanagementapi.testdatabuilders.MaintenanceJobBuilder;
import nl.pitstop.workshopmanagementapi.testdatabuilders.MaintenanceJobFinishedEventBuilder;
import nl.pitstop.workshopmanagementapi.testdatabuilders.MaintenanceJobPlannedEventBuilder;
import nl.pitstop.workshopmanagementapi.testdatabuilders.PlanMaintenanceJobCommandBuilder;
import nl.pitstop.workshopmanagementapi.testdatabuilders.VehicleBuilder;
import nl.pitstop.workshopmanagementapi.testdatabuilders.WorkshopPlanningCreatedEventBuilder;
import org.junit.jupiter.api.Test;

/**
 * Tests of the {@link WorkshopPlanning} aggregate. The planning date is a {@code LocalDate}; the tests use
 * {@code date.atStartOfDay()} where they pass it to an event or add hours to it.
 */
class WorkshopPlanningTests {

    @Test
    void create_Should_Create_A_New_Instance() {
        // arrange
        LocalDate date = LocalDate.now();

        // act
        WorkshopPlanning sut = WorkshopPlanning.create(date);
        List<WorkshopPlanningEvent> events = sut.getEvents();

        // assert
        assertThat(sut).isNotNull();
        assertThat(sut.getId()).isNotNull();
        assertThat(sut.getId().toLocalDate()).isEqualTo(date);
        assertThat(sut.getOriginalVersion()).isEqualTo(0);
        assertThat(sut.getVersion()).isEqualTo(1);
        assertThat(sut.getJobs()).hasSize(0);
        assertThat(events).hasOnlyElementsOfType(WorkshopPlanningCreated.class);
    }

    @Test
    void plan_MaintenanceJob_Should_Add_A_New_MaintenanceJob() {
        // arrange
        LocalDate date = LocalDate.now();
        List<WorkshopPlanningEvent> initializingEvents = List.of(
                new WorkshopPlanningCreatedEventBuilder().withDate(date.atStartOfDay()).build()
        );
        WorkshopPlanning sut = new WorkshopPlanning(date, initializingEvents);

        PlanMaintenanceJob command = new PlanMaintenanceJobCommandBuilder()
                .build();

        // act
        sut.planMaintenanceJob(command);
        List<WorkshopPlanningEvent> events = sut.getEvents();

        // assert
        assertThat(sut).isNotNull();
        assertThat(sut.getId()).isNotNull();
        assertThat(sut.getId().toLocalDate()).isEqualTo(date);
        assertThat(sut.getOriginalVersion()).isEqualTo(1);
        assertThat(sut.getVersion()).isEqualTo(2);
        MaintenanceJob job = sut.getJobs().getFirst();
        assertThat(job.getId()).isEqualTo(command.jobId());
        assertThat(job.getPlannedTimeslot().startTime()).isEqualTo(command.startTime());
        assertThat(job.getPlannedTimeslot().endTime()).isEqualTo(command.endTime());
        assertThat(job.getCustomer().getId()).isEqualTo(command.customerInfo().id());
        assertThat(job.getCustomer().getName()).isEqualTo(command.customerInfo().name());
        assertThat(job.getCustomer().getTelephoneNumber()).isEqualTo(command.customerInfo().telephoneNumber());
        assertThat(job.getVehicle().getId().value()).isEqualTo(command.vehicleInfo().licenseNumber());
        assertThat(job.getVehicle().getBrand()).isEqualTo(command.vehicleInfo().brand());
        assertThat(job.getVehicle().getType()).isEqualTo(command.vehicleInfo().type());
        assertThat(job.getVehicle().getOwnerId()).isEqualTo(command.customerInfo().id());
        assertThat(job.getDescription()).isEqualTo(command.description());
        assertThat(events).hasOnlyElementsOfType(MaintenanceJobPlanned.class);
    }

    @Test
    void plan_MaintenanceJob_That_Spans_Two_Days_Should_Throw_Exception() {
        // arrange
        LocalDate date = LocalDate.now();
        List<WorkshopPlanningEvent> initializingEvents = List.of(
                new WorkshopPlanningCreatedEventBuilder().withDate(date.atStartOfDay()).build()
        );
        WorkshopPlanning sut = new WorkshopPlanning(date, initializingEvents);

        MaintenanceJobBuilder maintenanceJobBuilder = new MaintenanceJobBuilder();
        maintenanceJobBuilder
                .withStartTime(LocalDate.now().atStartOfDay().minusDays(2)); // to make the job span multiple days
        PlanMaintenanceJob command = new PlanMaintenanceJobCommandBuilder()
                .withMaintenanceJobBuilder(maintenanceJobBuilder)
                .build();

        // act
        var thrownException =
                assertThrows(BusinessRuleViolationException.class, () -> sut.planMaintenanceJob(command));

        // assert
        assertThat(thrownException.getMessage())
                .isEqualTo("Start-time and end-time of a Maintenance Job must be within a 1 day.");
    }

    @Test
    void planning_Too_Much_MaintenanceJobs_In_Parallel_Should_Throw_Exception() {
        // arrange
        LocalDate date = LocalDate.now();
        List<WorkshopPlanningEvent> initializingEvents = List.of(
                new WorkshopPlanningCreatedEventBuilder().withDate(date.atStartOfDay()).build()
        );
        WorkshopPlanning sut = new WorkshopPlanning(date, initializingEvents);

        VehicleBuilder vehicleBuilder = new VehicleBuilder();
        PlanMaintenanceJobCommandBuilder commandBuilder = new PlanMaintenanceJobCommandBuilder()
                .withVehicleBuilder(vehicleBuilder);

        PlanMaintenanceJob command1 = commandBuilder.build();
        vehicleBuilder.withRandomLicenseNumber();
        PlanMaintenanceJob command2 = commandBuilder.build();
        vehicleBuilder.withRandomLicenseNumber();
        PlanMaintenanceJob command3 = commandBuilder.build();
        vehicleBuilder.withRandomLicenseNumber();
        PlanMaintenanceJob command4 = commandBuilder.build();

        // act
        sut.planMaintenanceJob(command1);
        sut.planMaintenanceJob(command2);
        sut.planMaintenanceJob(command3);
        var thrownException = assertThrows(BusinessRuleViolationException.class, () -> {
            sut.planMaintenanceJob(command4); // 4th parallel job
        });

        // assert
        assertThat(thrownException.getMessage())
                .isEqualTo("Maintenancejob overlaps with more than 3 other jobs.");
    }

    @Test
    void plan_Two_MaintenanceJobs_In_Parallel_For_The_Same_Vehicle_Should_Throw_Exception() {
        // arrange
        LocalDate date = LocalDate.now();
        List<WorkshopPlanningEvent> initializingEvents = List.of(
                new WorkshopPlanningCreatedEventBuilder().withDate(date.atStartOfDay()).build()
        );
        WorkshopPlanning sut = new WorkshopPlanning(date, initializingEvents);
        PlanMaintenanceJob command = new PlanMaintenanceJobCommandBuilder()
                .build();

        // act
        sut.planMaintenanceJob(command);
        var thrownException = assertThrows(BusinessRuleViolationException.class, () -> {
            sut.planMaintenanceJob(command); // parallel job for same vehicle
        });

        // assert
        assertThat(thrownException.getMessage())
                .isEqualTo("Only 1 maintenance job can be executed on a vehicle during a certain time-slot.");
    }

    @Test
    void finish_MaintenanceJob_Should_Finish_An_Unfinished_MaintenanceJob() {
        // arrange
        LocalDate date = LocalDate.now();
        UUID jobId = UUID.randomUUID();
        LocalDateTime startTime = date.atStartOfDay().plusHours(8);
        LocalDateTime endTime = date.atStartOfDay().plusHours(11);
        LocalDateTime actualStartTime = date.atStartOfDay().plusHours(9);
        LocalDateTime actualEndTime = date.atStartOfDay().plusHours(12);
        List<WorkshopPlanningEvent> initializingEvents = List.of(
                new WorkshopPlanningCreatedEventBuilder()
                        .withDate(date.atStartOfDay())
                        .build(),
                new MaintenanceJobPlannedEventBuilder()
                        .withStartTime(startTime)
                        .withEndTime(endTime)
                        .withJobId(jobId)
                        .build()
        );
        WorkshopPlanning sut = new WorkshopPlanning(date, initializingEvents);

        FinishMaintenanceJob command = new FinishMaintenanceJobCommandBuilder()
                .withJobId(jobId)
                .withActualStartTime(actualStartTime)
                .withActualEndTime(actualEndTime)
                .build();

        // act
        sut.finishMaintenanceJob(command);
        List<WorkshopPlanningEvent> events = sut.getEvents();

        // assert
        assertThat(sut).isNotNull();
        assertThat(sut.getId()).isNotNull();
        assertThat(sut.getId().toLocalDate()).isEqualTo(date);
        assertThat(sut.getOriginalVersion()).isEqualTo(2);
        assertThat(sut.getVersion()).isEqualTo(3);
        MaintenanceJob job = sut.getJobs().get(0);
        assertThat(job.getId()).isEqualTo(command.jobId());
        assertThat(job.getPlannedTimeslot().startTime()).isEqualTo(startTime);
        assertThat(job.getPlannedTimeslot().endTime()).isEqualTo(endTime);
        assertThat(job.getActualTimeslot().startTime()).isEqualTo(command.startTime());
        assertThat(job.getActualTimeslot().endTime()).isEqualTo(command.endTime());
        assertThat(job.getNotes()).isEqualTo(command.notes());
        assertThat(events).hasOnlyElementsOfType(MaintenanceJobFinished.class);
    }

    @Test
    void finish_An_Already_Finished_MaintenanceJob_Should_Throw_Exception() {
        // arrange
        LocalDate date = LocalDate.now();
        UUID jobId = UUID.randomUUID();
        LocalDateTime startTime = date.atStartOfDay().plusHours(8);
        LocalDateTime endTime = date.atStartOfDay().plusHours(11);
        LocalDateTime actualStartTime = date.atStartOfDay().plusHours(9);
        LocalDateTime actualEndTime = date.atStartOfDay().plusHours(12);
        String notes = "Ok";
        List<WorkshopPlanningEvent> initializingEvents = List.of(
                new WorkshopPlanningCreatedEventBuilder()
                        .withDate(date.atStartOfDay())
                        .build(),
                new MaintenanceJobPlannedEventBuilder()
                        .withStartTime(startTime)
                        .withEndTime(endTime)
                        .withJobId(jobId)
                        .build(),
                new MaintenanceJobFinishedEventBuilder()
                        .withJobId(jobId)
                        .withActualStartTime(actualStartTime)
                        .withActualEndTime(actualEndTime)
                        .withNotes(notes)
                        .build()
        );
        WorkshopPlanning sut = new WorkshopPlanning(date, initializingEvents);

        FinishMaintenanceJob command = new FinishMaintenanceJobCommandBuilder()
                .withJobId(jobId)
                .withActualStartTime(actualStartTime)
                .withActualEndTime(actualEndTime)
                .withNotes(notes)
                .build();

        // act
        var thrownException =
                assertThrows(BusinessRuleViolationException.class, () ->
                        sut.finishMaintenanceJob(command));

        // assert
        assertThat(thrownException.getMessage())
                .isEqualTo("An already finished job can not be finished.");
    }
}
