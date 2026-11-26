package nl.pitstop.invoiceservice.modeltests;

import static org.assertj.core.api.Assertions.assertThat;

import nl.pitstop.invoiceservice.events.MaintenanceJobPlanned;
import nl.pitstop.invoiceservice.model.MaintenanceJob;
import nl.pitstop.invoiceservice.testdatabuilders.MaintenanceJobPlannedEventBuilder;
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
        assertThat(sut.jobId()).isEqualTo(builder.getJobId());
        assertThat(sut.customerId()).isEqualTo(builder.getCustomerId());
        assertThat(sut.licenseNumber()).isEqualTo(builder.getLicenseNumber());
        assertThat(sut.description()).isEqualTo(builder.getDescription());
    }

    @Test
    void createFrom_Should_Set_Finished_And_InvoiceSent_To_False() {
        // arrange
        MaintenanceJobPlanned ev = new MaintenanceJobPlannedEventBuilder().build();

        // act
        MaintenanceJob sut = MaintenanceJob.createFrom(ev);

        // assert
        assertThat(sut.startTime()).isNull();
        assertThat(sut.endTime()).isNull();
        assertThat(sut.finished()).isFalse();
        assertThat(sut.invoiceSent()).isFalse();
    }
}
