package nl.pitstop.notificationservice.modeltests;

import static org.assertj.core.api.Assertions.assertThat;

import nl.pitstop.notificationservice.events.MaintenanceJobPlanned;
import nl.pitstop.notificationservice.model.MaintenanceJob;
import nl.pitstop.notificationservice.testdatabuilders.MaintenanceJobPlannedEventBuilder;
import org.junit.jupiter.api.Test;

class MaintenanceJobTests {

    @Test
    void createFrom_Should_Map_All_Fields_From_MaintenanceJobPlanned_Event() {
        // arrange
        MaintenanceJobPlannedEventBuilder builder = new MaintenanceJobPlannedEventBuilder();
        MaintenanceJobPlanned ev = builder.build();

        // act
        MaintenanceJob sut = MaintenanceJob.createFrom(ev);

        // assert
        assertThat(sut.jobId()).isEqualTo(builder.getJobId().toString());
        assertThat(sut.customerId()).isEqualTo(builder.getCustomerId());
        assertThat(sut.licenseNumber()).isEqualTo(builder.getLicenseNumber());
        assertThat(sut.startTime()).isEqualTo(builder.getStartTime());
        assertThat(sut.description()).isEqualTo(builder.getDescription());
    }
}
