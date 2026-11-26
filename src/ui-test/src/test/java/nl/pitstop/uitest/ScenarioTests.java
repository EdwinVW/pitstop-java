package nl.pitstop.uitest;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import nl.pitstop.uitest.pagemodel.PitstopApp;
import nl.pitstop.uitest.pagemodel.pages.customermanagement.CustomerDetailsPage;
import nl.pitstop.uitest.pagemodel.pages.customermanagement.CustomerManagementPage;
import nl.pitstop.uitest.pagemodel.pages.customermanagement.RegisterCustomerPage;
import nl.pitstop.uitest.pagemodel.pages.vehiclemanagement.RegisterVehiclePage;
import nl.pitstop.uitest.pagemodel.pages.vehiclemanagement.VehicleDetailsPage;
import nl.pitstop.uitest.pagemodel.pages.vehiclemanagement.VehicleManagementPage;
import nl.pitstop.uitest.pagemodel.pages.workshopmanagement.FinishMaintenanceJobPage;
import nl.pitstop.uitest.pagemodel.pages.workshopmanagement.MaintenanceJobDetailsPage;
import nl.pitstop.uitest.pagemodel.pages.workshopmanagement.RegisterMaintenanceJobPage;
import nl.pitstop.uitest.pagemodel.pages.workshopmanagement.WorkshopManagementPage;
import nl.pitstop.uitest.testutils.TestDataPrimitives;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * End-to-end scenario against a running Pitstop stack (WebApp on {@link TestConstants#PITSTOP_START_URL}, SQL Server
 * on {@link TestConstants#SQL_URL}). Tagged {@code e2e}, so it only runs with {@code mvn test -Dgroups=e2e}.
 */
@Tag("e2e")
class ScenarioTests {

    private String testrunId;
    private PitstopApp pitstopApp;
    private String licenseNumber;
    private String customerName;
    private String address;
    private String city;
    private String postalCode;
    private String phoneNumber;
    private String email;
    private String vehicleBrand;
    private String vehicleModel;
    private String jobDescription;

    @BeforeEach
    void initialize() throws Exception {
        DatabaseCleaner.clearAll();

        // A UUID without dashes: 32 hex digits.
        testrunId = UUID.randomUUID().toString().replace("-", "");
        licenseNumber = TestDataPrimitives.generateRandomLicenseNumber();
        customerName = TestDataPrimitives.randomName() + " " + testrunId;
        address = TestDataPrimitives.randomAddress();
        city = TestDataPrimitives.randomCity();
        postalCode = TestDataPrimitives.randomPostalCode();
        phoneNumber = TestDataPrimitives.randomPhoneNumber();
        email = TestDataPrimitives.randomEmailAddress();
        TestDataPrimitives.CarType carType = TestDataPrimitives.randomCar();
        vehicleBrand = carType.brand();
        vehicleModel = carType.model();
        jobDescription = TestDataPrimitives.randomDescription() + " " + testrunId;

        pitstopApp = PitstopApp.create(testrunId, TestConstants.PITSTOP_START_URL);
        pitstopApp.start();
    }

    @Test
    void full_MaintenanceJob_Process() {
        try {
            // Register Customer
            CustomerManagementPage customerManagementPage = pitstopApp.getMenu().customerManagement();
            RegisterCustomerPage registerCustomerPage = customerManagementPage.registerCustomer();
            CustomerManagementPage cancelledPage = registerCustomerPage.cancel();
            RegisterCustomerPage registerCustomerPage2 = cancelledPage.registerCustomer();
            RegisterCustomerPage filledPage = registerCustomerPage2.fillCustomerDetails(
                    customerName, address, city, postalCode, phoneNumber, email);
            CustomerManagementPage submittedPage = filledPage.submit();
            CustomerDetailsPage customerDetailsPage = submittedPage.selectCustomer(customerName);
            customerDetailsPage.back();

            // Register Vehicle
            VehicleManagementPage vehicleManagementPage = pitstopApp.getMenu().vehicleManagement();
            RegisterVehiclePage registerVehiclePage = vehicleManagementPage.registerVehicle();
            VehicleManagementPage cancelledVehiclePage = registerVehiclePage.cancel();
            RegisterVehiclePage registerVehiclePage2 = cancelledVehiclePage.registerVehicle();
            RegisterVehiclePage filledVehiclePage = registerVehiclePage2.fillVehicleDetails(
                    licenseNumber, vehicleBrand, vehicleModel, customerName);
            VehicleManagementPage submittedVehiclePage = filledVehiclePage.submit();
            VehicleDetailsPage vehicleDetailsPage = submittedVehiclePage.selectVehicle(licenseNumber);
            vehicleDetailsPage.back();

            // Register MaintenanceJob
            // Known issue (Q68): the scenario does not wait TestConstants.EVENT_PROCESSING_DELAY here; the vehicle
            // must have reached the WorkshopManagement read model by the time the "schedule
            // maintenance" page is rendered (the navigations in between give the EventHandler that time).
            WorkshopManagementPage workshopManagementPage = pitstopApp.getMenu().workshopManagement();
            RegisterMaintenanceJobPage registerMaintenanceJobPage = workshopManagementPage.registerMaintenanceJob();
            WorkshopManagementPage cancelledJobPage = registerMaintenanceJobPage.cancel();
            RegisterMaintenanceJobPage registerMaintenanceJobPage2 = cancelledJobPage.registerMaintenanceJob();
            RegisterMaintenanceJobPage filledJobPage = registerMaintenanceJobPage2.fillJobDetails(
                    "08:00", "12:00", jobDescription, licenseNumber);
            WorkshopManagementPage submittedJobPage = filledJobPage.submit();
            MaintenanceJobDetailsPage jobDetailsPage = submittedJobPage.selectMaintenanceJob(jobDescription);
            jobDetailsPage.back();

            // Complete MaintenanceJob
            WorkshopManagementPage workshopManagementPage2 = pitstopApp.getMenu().workshopManagement();
            MaintenanceJobDetailsPage jobDetailsPage2 = workshopManagementPage2.selectMaintenanceJob(jobDescription);
            String beforeJobStatus = jobDetailsPage2.getJobStatus();
            FinishMaintenanceJobPage finishJobPage = jobDetailsPage2.complete();
            FinishMaintenanceJobPage filledFinishJobPage = finishJobPage.fillJobDetails(
                    "08:00", "11:00", "Mechanic notes " + testrunId);
            MaintenanceJobDetailsPage completedJobPage = filledFinishJobPage.complete();
            completedJobPage.back();

            // Select MaintenanceJob
            WorkshopManagementPage workshopManagementPage3 = pitstopApp.getMenu().workshopManagement();
            MaintenanceJobDetailsPage finalJobDetailsPage =
                    workshopManagementPage3.selectMaintenanceJob(jobDescription);
            String afterJobStatus = finalJobDetailsPage.getJobStatus();
            finalJobDetailsPage.back();

            // assert
            assertThat(beforeJobStatus).isEqualTo("Planned");
            assertThat(afterJobStatus).isEqualTo("Completed");
        } finally {
            // cleanup
            pitstopApp.stop();
        }
    }
}
