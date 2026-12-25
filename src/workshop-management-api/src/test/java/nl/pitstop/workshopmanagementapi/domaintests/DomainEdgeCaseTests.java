package nl.pitstop.workshopmanagementapi.domaintests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import nl.pitstop.workshopmanagementapi.commands.FinishMaintenanceJob;
import nl.pitstop.workshopmanagementapi.commands.PlanMaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.WorkshopPlanning;
import nl.pitstop.workshopmanagementapi.domain.exceptions.BusinessRuleViolationException;
import nl.pitstop.workshopmanagementapi.domain.exceptions.InvalidValueException;
import nl.pitstop.workshopmanagementapi.domain.exceptions.MaintenanceJobNotFoundException;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.LicenseNumber;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.Timeslot;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.WorkshopPlanningId;
import nl.pitstop.workshopmanagementapi.events.MaintenanceJobPlanned;
import nl.pitstop.workshopmanagementapi.events.VehicleInfo;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningCreated;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningEvent;
import nl.pitstop.workshopmanagementapi.testdatabuilders.FinishMaintenanceJobCommandBuilder;
import nl.pitstop.workshopmanagementapi.testdatabuilders.PlanMaintenanceJobCommandBuilder;
import nl.pitstop.workshopmanagementapi.testdatabuilders.WorkshopPlanningCreatedEventBuilder;
import org.junit.jupiter.api.Test;

/**
 * Edge cases of the domain that are easy to break: regex semantics, the job-not-found message, event-sourcing
 * versions, and the license-number normalization.
 */
class DomainEdgeCaseTests {

    @Test
    void licenseNumber_ValidFormats_Are_Accepted_Case_Insensitive() {
        assertThat(LicenseNumber.create("AB-123-C").value()).isEqualTo("AB-123-C");
        assertThat(LicenseNumber.create("ab-123-c").value()).isEqualTo("AB-123-C"); // normalized to upper case
        assertThat(LicenseNumber.create("1-ABC-23").value()).isEqualTo("1-ABC-23");
        assertThat(LicenseNumber.create("123-456-789").value()).isEqualTo("123-456-789");
    }

    @Test
    void licenseNumber_Regex_Handles_Line_Terminators_And_Unicode_Digits() {
        // $ also matches before a final "\n" (so this is accepted), but not before a final "\r" (known issue).
        assertThat(LicenseNumber.create("AB-12-CD\n").value()).isEqualTo("AB-12-CD\n");
        assertThatThrownBy(() -> LicenseNumber.create("AB-12-CD\r")).isInstanceOf(InvalidValueException.class);
        // \d matches every Unicode decimal digit, e.g. Arabic-Indic digits.
        assertThat(LicenseNumber.create("١٢-AB-34").value()).isEqualTo("١٢-AB-34");
        // Groups of 4 characters, and mixed digits/letters within a group, are rejected.
        assertThatThrownBy(() -> LicenseNumber.create("ABCD-12-CD")).isInstanceOf(InvalidValueException.class);
        assertThatThrownBy(() -> LicenseNumber.create("A1-12-CD")).isInstanceOf(InvalidValueException.class);
    }

    @Test
    void timeslot_With_Equal_StartTime_And_EndTime_Should_Throw_Exception() {
        LocalDateTime time = LocalDate.now().atStartOfDay().plusHours(8);

        assertThatThrownBy(() -> Timeslot.create(time, time))
                .isInstanceOf(InvalidValueException.class)
                .hasMessage("The specified start-time may not be after the specified end-time.");
    }

    @Test
    void workshopPlanningId_Is_The_Date_Formatted_yyyy_MM_dd() {
        WorkshopPlanningId id = WorkshopPlanningId.create(LocalDate.of(2026, 3, 7));

        assertThat(id.value()).isEqualTo("2026-03-07");
        assertThat(id.toLocalDate()).isEqualTo(LocalDate.of(2026, 3, 7));
        assertThat(id).isEqualTo(new WorkshopPlanningId("2026-03-07"));
    }

    @Test
    void create_Raises_WorkshopPlanningCreated_With_The_Date_At_Midnight() {
        LocalDate date = LocalDate.of(2026, 11, 26);

        WorkshopPlanning sut = WorkshopPlanning.create(date);

        WorkshopPlanningCreated created = (WorkshopPlanningCreated) sut.getEvents().getFirst();
        assertThat(created.date()).isEqualTo(LocalDateTime.of(2026, 11, 26, 0, 0));
        assertThat(created.messageType()).isEqualTo("WorkshopPlanningCreated");
        assertThat(created.messageId()).isNotNull();
    }

    @Test
    void replaying_Events_Sets_Both_Versions_And_Raises_No_Events() {
        LocalDate date = LocalDate.now();
        List<WorkshopPlanningEvent> history = List.of(
                new WorkshopPlanningCreatedEventBuilder().withDate(date.atStartOfDay()).build(),
                MaintenanceJobPlanned.createFrom(new PlanMaintenanceJobCommandBuilder().build()));

        WorkshopPlanning sut = new WorkshopPlanning(date, history);

        assertThat(sut.getOriginalVersion()).isEqualTo(2);
        assertThat(sut.getVersion()).isEqualTo(2);
        assertThat(sut.getEvents()).isEmpty();
        assertThat(sut.getJobs()).hasSize(1);
    }

    @Test
    void new_Planning_Without_Events_Has_No_Jobs_List() {
        // The jobs list is created by applying WorkshopPlanningCreated.
        WorkshopPlanning sut = new WorkshopPlanning(LocalDate.now());

        assertThat(sut.getJobs()).isNull();
        assertThat(sut.getVersion()).isZero();
    }

    @Test
    void clearEvents_Clears_The_Raised_Events_But_Not_The_Version() {
        WorkshopPlanning sut = WorkshopPlanning.create(LocalDate.now());

        sut.clearEvents();

        assertThat(sut.getEvents()).isEmpty();
        assertThat(sut.getVersion()).isEqualTo(1);
    }

    @Test
    void finish_Unknown_MaintenanceJob_Should_Throw_NotFound() {
        WorkshopPlanning sut = WorkshopPlanning.create(LocalDate.now());
        UUID jobId = UUID.randomUUID();
        FinishMaintenanceJob command = new FinishMaintenanceJobCommandBuilder().withJobId(jobId).build();

        assertThatThrownBy(() -> sut.finishMaintenanceJob(command))
                .isInstanceOf(MaintenanceJobNotFoundException.class)
                .hasMessage("Maintenance job with id " + jobId + " not found.");
        assertThat(sut.getVersion()).isEqualTo(1);
    }

    @Test
    void licenseNumber_Other_Case_Is_The_Same_Value() {
        assertThat(LicenseNumber.create("ab-12-cd")).isEqualTo(LicenseNumber.create("AB-12-CD"));
    }

    @Test
    void same_Vehicle_Rule_Treats_License_Numbers_Case_Insensitive() {
        WorkshopPlanning sut = WorkshopPlanning.create(LocalDate.now());
        PlanMaintenanceJob command = new PlanMaintenanceJobCommandBuilder().build();
        PlanMaintenanceJob sameVehicleOtherCase = withLowercaseLicenseNumber(command);

        sut.planMaintenanceJob(command);

        // Both license numbers are normalized to upper case, so this is the same vehicle in the same time slot.
        assertThatThrownBy(() -> sut.planMaintenanceJob(sameVehicleOtherCase))
                .isInstanceOf(BusinessRuleViolationException.class);
        assertThat(sut.getJobs()).hasSize(1);
    }

    @Test
    void plan_MaintenanceJob_With_Lowercase_License_Number_Stores_And_Publishes_Upper_Case() {
        WorkshopPlanning sut = WorkshopPlanning.create(LocalDate.now());
        PlanMaintenanceJob command = withLowercaseLicenseNumber(new PlanMaintenanceJobCommandBuilder().build());
        String expected = command.vehicleInfo().licenseNumber().toUpperCase(Locale.ROOT);

        sut.planMaintenanceJob(command);

        MaintenanceJobPlanned planned = (MaintenanceJobPlanned) sut.getEvents().getLast();
        assertThat(planned.vehicleInfo().licenseNumber()).isEqualTo(expected);
        assertThat(sut.getJobs().getFirst().getVehicle().getId().value()).isEqualTo(expected);
    }

    /** The same command, with a new message id and job id, and the license number in lowercase. */
    private static PlanMaintenanceJob withLowercaseLicenseNumber(PlanMaintenanceJob command) {
        VehicleInfo vehicle = command.vehicleInfo();
        return new PlanMaintenanceJob(UUID.randomUUID(), UUID.randomUUID(),
                command.startTime(), command.endTime(), command.customerInfo(),
                new VehicleInfo(vehicle.licenseNumber().toLowerCase(Locale.ROOT), vehicle.brand(), vehicle.type()),
                command.description());
    }

    @Test
    void plan_MaintenanceJob_With_StartTime_After_EndTime_Throws_InvalidValueException_Not_A_Rule_Violation() {
        WorkshopPlanning sut = WorkshopPlanning.create(LocalDate.now());
        PlanMaintenanceJob valid = new PlanMaintenanceJobCommandBuilder().build();
        PlanMaintenanceJob invalid = new PlanMaintenanceJob(UUID.randomUUID(), valid.jobId(), valid.endTime(),
                valid.startTime(), valid.customerInfo(), valid.vehicleInfo(), valid.description());

        // The API does not map InvalidValueException, so this is a 500 (not a 409).
        assertThatThrownBy(() -> sut.planMaintenanceJob(invalid)).isInstanceOf(InvalidValueException.class);
        assertThat(sut.getVersion()).isEqualTo(1);
    }
}
