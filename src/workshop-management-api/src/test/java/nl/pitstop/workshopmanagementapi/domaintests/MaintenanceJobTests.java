package nl.pitstop.workshopmanagementapi.domaintests;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import nl.pitstop.workshopmanagementapi.domain.entities.MaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.Timeslot;
import nl.pitstop.workshopmanagementapi.testdatabuilders.MaintenanceJobBuilder;
import org.junit.jupiter.api.Test;

class MaintenanceJobTests {

    @Test
    void plan_Should_Create_A_New_Job() {
        // arrange
        MaintenanceJobBuilder maintenanceJobBuilder = new MaintenanceJobBuilder();
        MaintenanceJob sut = maintenanceJobBuilder
                .build();

        // act
        // sut.plan() is called by the Testdata Builder

        // assert
        assertThat(sut.getId()).isEqualTo(maintenanceJobBuilder.getJobId());
        assertThat(sut.getPlannedTimeslot().startTime()).isEqualTo(maintenanceJobBuilder.getStartTime());
        assertThat(sut.getPlannedTimeslot().endTime()).isEqualTo(maintenanceJobBuilder.getEndTime());
        assertThat(sut.getCustomer().getId()).isEqualTo(maintenanceJobBuilder.getCustomerBuilder().getId());
        assertThat(sut.getCustomer().getName()).isEqualTo(maintenanceJobBuilder.getCustomerBuilder().getName());
        assertThat(sut.getCustomer().getTelephoneNumber())
                .isEqualTo(maintenanceJobBuilder.getCustomerBuilder().getTelephoneNumber());
        assertThat(sut.getVehicle().getId()).isEqualTo(maintenanceJobBuilder.getVehicleBuilder().getLicenseNumber());
        assertThat(sut.getVehicle().getBrand()).isEqualTo(maintenanceJobBuilder.getVehicleBuilder().getBrand());
        assertThat(sut.getVehicle().getType()).isEqualTo(maintenanceJobBuilder.getVehicleBuilder().getType());
        assertThat(sut.getVehicle().getOwnerId()).isEqualTo(maintenanceJobBuilder.getVehicleBuilder().getOwnerId());
        assertThat(sut.getDescription()).isEqualTo(maintenanceJobBuilder.getDescription());
        assertThat(sut.getActualTimeslot()).isNull();
        assertThat(sut.getNotes()).isNull();
        assertThat(sut.getStatus()).isEqualTo("Planned");
    }

    @Test
    void finish_Should_Finish_An_Existing_Job() {
        // arrange
        MaintenanceJobBuilder maintenanceJobBuilder = new MaintenanceJobBuilder();
        MaintenanceJob sut = maintenanceJobBuilder
                .build();

        LocalDateTime actualStartTime = maintenanceJobBuilder.getStartTime().plusMinutes(30);
        LocalDateTime actualEndTime = maintenanceJobBuilder.getEndTime().plusMinutes(15);
        Timeslot actualTimeslot = Timeslot.create(actualStartTime, actualEndTime);
        String notes = "Mechanic notes " + maintenanceJobBuilder.getJobId();

        // act
        sut.finish(actualTimeslot, notes);

        // assert
        assertThat(sut.getId()).isEqualTo(maintenanceJobBuilder.getJobId());
        assertThat(sut.getPlannedTimeslot().startTime()).isEqualTo(maintenanceJobBuilder.getStartTime());
        assertThat(sut.getPlannedTimeslot().endTime()).isEqualTo(maintenanceJobBuilder.getEndTime());
        assertThat(sut.getCustomer().getId()).isEqualTo(maintenanceJobBuilder.getCustomerBuilder().getId());
        assertThat(sut.getCustomer().getName()).isEqualTo(maintenanceJobBuilder.getCustomerBuilder().getName());
        assertThat(sut.getCustomer().getTelephoneNumber())
                .isEqualTo(maintenanceJobBuilder.getCustomerBuilder().getTelephoneNumber());
        assertThat(sut.getVehicle().getId()).isEqualTo(maintenanceJobBuilder.getVehicleBuilder().getLicenseNumber());
        assertThat(sut.getVehicle().getBrand()).isEqualTo(maintenanceJobBuilder.getVehicleBuilder().getBrand());
        assertThat(sut.getVehicle().getType()).isEqualTo(maintenanceJobBuilder.getVehicleBuilder().getType());
        assertThat(sut.getVehicle().getOwnerId()).isEqualTo(maintenanceJobBuilder.getVehicleBuilder().getOwnerId());
        assertThat(sut.getDescription()).isEqualTo(maintenanceJobBuilder.getDescription());
        assertThat(sut.getActualTimeslot()).isEqualTo(actualTimeslot);
        assertThat(sut.getNotes()).isEqualTo(notes);
        assertThat(sut.getStatus()).isEqualTo("Completed");
    }
}
