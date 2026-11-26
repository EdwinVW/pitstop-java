package nl.pitstop.webapp.controllers;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.util.UriComponentsBuilder;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import nl.pitstop.webapp.commands.FinishMaintenanceJob;
import nl.pitstop.webapp.commands.PlanMaintenanceJob;
import nl.pitstop.webapp.models.BusinessRuleViolation;
import nl.pitstop.webapp.models.Customer;
import nl.pitstop.webapp.models.MaintenanceJob;
import nl.pitstop.webapp.models.Vehicle;
import nl.pitstop.webapp.models.WorkshopPlanning;
import nl.pitstop.webapp.restclients.WorkshopManagementApi;
import nl.pitstop.webapp.viewmodels.SelectListItem;
import nl.pitstop.webapp.viewmodels.WorkshopManagementDetailsViewModel;
import nl.pitstop.webapp.viewmodels.WorkshopManagementFinishViewModel;
import nl.pitstop.webapp.viewmodels.WorkshopManagementNewViewModel;
import nl.pitstop.webapp.viewmodels.WorkshopManagementOfflineViewModel;
import nl.pitstop.webapp.viewmodels.WorkshopManagementViewModel;

import tools.jackson.databind.json.JsonMapper;

/**
 * Workshop management: the planning of a day (with previous/next/today navigation), job details, scheduling a
 * job (incl. a business-rule violation shown on the New view) and finishing a job. Routes are lowercase.
 */
@Controller
@RequestMapping("/workshopmanagement")
public class WorkshopManagementController {

    private static final Logger log = LoggerFactory.getLogger(WorkshopManagementController.class);

    private final WorkshopManagementApi workshopManagementApi;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final ResiliencyHelper resiliencyHelper;

    public WorkshopManagementController(WorkshopManagementApi workshopManagementApi, JsonMapper jsonMapper,
            Clock clock) {
        this.workshopManagementApi = workshopManagementApi;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        this.resiliencyHelper = new ResiliencyHelper(log);
    }

    /** The planning of a day; without (or with an unreadable) {@code planningDate}: today. */
    @GetMapping({"", "/index"})
    public ModelAndView index(@RequestParam(name = "planningDate", required = false) String planningDateValue) {
        return resiliencyHelper.executeResilient(() -> {
            LocalDateTime planningDate = PlanningDates.parseOrNull(planningDateValue);
            if (planningDate == null) {
                planningDate = LocalDate.now(clock).atStartOfDay();
            }

            List<MaintenanceJob> maintenanceJobs = new ArrayList<>();

            // get planning
            String dateStr = PlanningDates.format(planningDate);
            WorkshopPlanning planning = workshopManagementApi.getWorkshopPlanning(dateStr);
            if (planning != null && planning.getJobs() != null && !planning.getJobs().isEmpty()) {
                maintenanceJobs.addAll(planning.getJobs().stream()
                        .sorted(Comparator.comparing(MaintenanceJob::getStartTime))
                        .toList());
            }

            var model = new WorkshopManagementViewModel(planningDate, maintenanceJobs);
            // The view needs "today" (the "Today" link and whether "Schedule Maintenance" is shown): the
            // controller passes it from the injected clock.
            return new ModelAndView("workshopmanagement/index", "model", model)
                    .addObject("today", LocalDate.now(clock));
        }, offlineView());
    }

    /** An unknown job gives a {@code null}; the view then fails while rendering (error page; known issue). */
    @GetMapping("/details")
    public ModelAndView details(@RequestParam(name = "planningDate", required = false) String planningDateValue,
            @RequestParam(name = "jobId", required = false) String jobId) {
        LocalDateTime planningDate = PlanningDates.parseOrMinValue(planningDateValue);
        return resiliencyHelper.executeResilient(() -> {
            String dateStr = PlanningDates.format(planningDate);
            var model = new WorkshopManagementDetailsViewModel(planningDate,
                    workshopManagementApi.getMaintenanceJob(dateStr, jobId));
            return new ModelAndView("workshopmanagement/details", "model", model);
        }, offlineView());
    }

    @GetMapping("/new")
    public ModelAndView newMaintenanceJob(
            @RequestParam(name = "planningDate", required = false) String planningDateValue) {
        LocalDateTime planningDate = PlanningDates.parseOrMinValue(planningDateValue);
        return resiliencyHelper.executeResilient(() -> {
            LocalTime startTime = LocalTime.of(8, 0);

            var model = new WorkshopManagementNewViewModel();
            model.setId(UUID.randomUUID());
            model.setDate(planningDate);
            model.setStartTime(startTime);
            model.setEndTime(startTime.plusHours(2));
            model.setVehicles(getAvailableVehiclesList());
            return newView(model, ModelState.empty());
        }, offlineView());
    }

    /** Known issue: an unknown job gives a {@code null} and a NullPointerException → retries → Offline view. */
    @GetMapping("/finish")
    public ModelAndView finish(@RequestParam(name = "planningDate", required = false) String planningDateValue,
            @RequestParam(name = "jobId", required = false) String jobId) {
        LocalDateTime planningDate = PlanningDates.parseOrMinValue(planningDateValue);
        return resiliencyHelper.executeResilient(() -> {
            String dateStr = PlanningDates.format(planningDate);
            MaintenanceJob job = workshopManagementApi.getMaintenanceJob(dateStr, jobId);
            var model = new WorkshopManagementFinishViewModel();
            model.setId(job.getId());
            model.setDate(planningDate);
            model.setActualStartTime(job.getStartTime().toLocalTime());
            model.setActualEndTime(job.getEndTime().toLocalTime());
            return new ModelAndView("workshopmanagement/finish", "model", model)
                    .addObject("modelState", ModelState.empty());
        }, offlineView());
    }

    /**
     * Plans the job. Error handling:
     * <ul>
     *   <li>409 (business-rule violation): the New view again, with the API's message and the vehicle list.</li>
     *   <li>Any other error status of these API calls ({@link RestClientResponseException}) is swallowed, and
     *       the user is sent to the planning as if the job was planned (known issue).</li>
     *   <li>Other exceptions (connection errors, an unknown vehicle or owner → {@code null} →
     *       NullPointerException) go to the resiliency helper: retries, then the Offline view.</li>
     * </ul>
     * The command gets a new job id; the {@code Id} generated by {@code New} is not used.
     */
    @PostMapping("/registermaintenancejob")
    public ModelAndView registerMaintenanceJob(
            @Valid @ModelAttribute("model") WorkshopManagementNewViewModel inputModel, BindingResult bindingResult,
            HttpServletRequest request) {
        ModelState modelState = ModelState.from(request.getParameterMap(), bindingResult);
        if (modelState.isValid()) {
            return resiliencyHelper.executeResilient(() -> {
                String dateStr = PlanningDates.format(inputModel.getDate());

                try {
                    // register maintenance job
                    LocalDateTime startTime = inputModel.getDate().plusNanos(inputModel.getStartTime().toNanoOfDay());
                    LocalDateTime endTime = inputModel.getDate().plusNanos(inputModel.getEndTime().toNanoOfDay());
                    Vehicle vehicle = workshopManagementApi.getVehicleByLicenseNumber(
                            inputModel.getSelectedVehicleLicenseNumber());
                    Customer customer = workshopManagementApi.getCustomerById(vehicle.getOwnerId());

                    var planMaintenanceJobCommand = new PlanMaintenanceJob(UUID.randomUUID(), UUID.randomUUID(),
                            startTime, endTime,
                            new PlanMaintenanceJob.CustomerInfo(customer.getCustomerId(), customer.getName(),
                                    customer.getTelephoneNumber()),
                            new PlanMaintenanceJob.VehicleInfo(vehicle.getLicenseNumber(), vehicle.getBrand(),
                                    vehicle.getType()),
                            inputModel.getDescription());
                    workshopManagementApi.planMaintenanceJob(dateStr, planMaintenanceJobCommand);
                } catch (RestClientResponseException ex) {
                    if (ex.getStatusCode().isSameCodeAs(HttpStatus.CONFLICT)) {
                        // add errormessage from API exception to model
                        var content = jsonMapper.readValue(ex.getResponseBodyAsString(), BusinessRuleViolation.class);
                        inputModel.setError(content.errorMessage());

                        // repopulate list of available vehicles in the model
                        inputModel.setVehicles(getAvailableVehiclesList());

                        // back to New view
                        return newView(inputModel, modelState);
                    }
                    // Known issue: any other error status is ignored.
                }

                return new ModelAndView("redirect:" + UriComponentsBuilder.fromPath("/workshopmanagement")
                        .queryParam("planningDate", dateStr).build().toUriString());
            }, offlineView());
        } else {
            // Not inside the resiliency helper: an API error here gives the error page.
            inputModel.setVehicles(getAvailableVehiclesList());
            return newView(inputModel, modelState);
        }
    }

    /**
     * Finishes the job. Known issue: the actual times are not required, so an empty one passes validation and
     * then fails on the missing value inside the resiliency helper: retries, then the Offline view.
     */
    @PostMapping("/finishmaintenancejob")
    public ModelAndView finishMaintenanceJob(
            @Valid @ModelAttribute("model") WorkshopManagementFinishViewModel inputModel, BindingResult bindingResult,
            HttpServletRequest request) {
        ModelState modelState = ModelState.from(request.getParameterMap(), bindingResult);
        if (modelState.isValid()) {
            return resiliencyHelper.executeResilient(() -> {
                String dateStr = PlanningDates.format(inputModel.getDate());
                LocalDateTime actualStartTime = inputModel.getDate()
                        .plusNanos(requireValue(inputModel.getActualStartTime()).toNanoOfDay());
                LocalDateTime actualEndTime = inputModel.getDate()
                        .plusNanos(requireValue(inputModel.getActualEndTime()).toNanoOfDay());

                var command = new FinishMaintenanceJob(UUID.randomUUID(), inputModel.getId(), actualStartTime,
                        actualEndTime, inputModel.getNotes());

                workshopManagementApi.finishMaintenanceJob(dateStr, inputModel.getId().toString(), command);

                return new ModelAndView("redirect:" + UriComponentsBuilder.fromPath("/workshopmanagement/details")
                        .queryParam("planningDate", dateStr)
                        .queryParam("jobId", inputModel.getId())
                        .build().toUriString());
            }, offlineView());
        } else {
            return new ModelAndView("workshopmanagement/finish", "model", inputModel)
                    .addObject("modelState", modelState);
        }
    }

    @RequestMapping("/error")
    public String error() {
        return "error";
    }

    private List<SelectListItem> getAvailableVehiclesList() {
        var vehicles = workshopManagementApi.getVehicles();
        return vehicles.stream()
                // Objects.toString(x, ""): a missing value prints as an empty string.
                .map(v -> new SelectListItem(v.getLicenseNumber(), "%s %s [%s]".formatted(
                        Objects.toString(v.getBrand(), ""), Objects.toString(v.getType(), ""),
                        Objects.toString(v.getLicenseNumber(), ""))))
                .toList();
    }

    /** Throws when there is no value. */
    private static LocalTime requireValue(LocalTime value) {
        if (value == null) {
            throw new IllegalStateException("Nullable object must have a value.");
        }
        return value;
    }

    private static ModelAndView newView(WorkshopManagementNewViewModel model, ModelState modelState) {
        return new ModelAndView("workshopmanagement/new", "model", model).addObject("modelState", modelState);
    }

    private static ModelAndView offlineView() {
        return new ModelAndView("workshopmanagement/offline", "model", new WorkshopManagementOfflineViewModel());
    }
}
