package nl.pitstop.webapp.controllers;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import nl.pitstop.webapp.commands.RegisterVehicle;
import nl.pitstop.webapp.models.Customer;
import nl.pitstop.webapp.models.Vehicle;
import nl.pitstop.webapp.restclients.CustomerManagementApi;
import nl.pitstop.webapp.restclients.VehicleManagementApi;
import nl.pitstop.webapp.viewmodels.SelectListItem;
import nl.pitstop.webapp.viewmodels.VehicleManagementDetailsViewModel;
import nl.pitstop.webapp.viewmodels.VehicleManagementNewViewModel;
import nl.pitstop.webapp.viewmodels.VehicleManagementOfflineViewModel;
import nl.pitstop.webapp.viewmodels.VehicleManagementViewModel;

/**
 * Vehicle management: overview, details and registration. Routes are lowercase.
 */
@Controller
@RequestMapping("/vehiclemanagement")
public class VehicleManagementController {

    private static final Logger log = LoggerFactory.getLogger(VehicleManagementController.class);

    private final VehicleManagementApi vehicleManagementApi;
    private final CustomerManagementApi customerManagementApi;
    private final ResiliencyHelper resiliencyHelper;

    public VehicleManagementController(VehicleManagementApi vehicleManagementApi,
            CustomerManagementApi customerManagementApi) {
        this.vehicleManagementApi = vehicleManagementApi;
        this.customerManagementApi = customerManagementApi;
        this.resiliencyHelper = new ResiliencyHelper(log);
    }

    @GetMapping({"", "/index"})
    public ModelAndView index() {
        return resiliencyHelper.executeResilient(() -> {
            var model = new VehicleManagementViewModel(vehicleManagementApi.getVehicles());
            return new ModelAndView("vehiclemanagement/index", "model", model);
        }, offlineView());
    }

    /**
     * Known issue: an unknown license number (or an unknown owner) gives a {@code null}, and the next line
     * fails with a {@code NullPointerException} inside the resiliency
     * helper, so it is retried 5 times and ends in the Offline view.
     */
    @GetMapping("/details")
    public ModelAndView details(@RequestParam(name = "licenseNumber", required = false) String licenseNumber) {
        return resiliencyHelper.executeResilient(() -> {
            Vehicle vehicle = vehicleManagementApi.getVehicleByLicenseNumber(licenseNumber);
            Customer customer = customerManagementApi.getCustomerById(vehicle.getOwnerId());

            var model = new VehicleManagementDetailsViewModel(vehicle, customer.getName());
            return new ModelAndView("vehiclemanagement/details", "model", model);
        }, offlineView());
    }

    @GetMapping("/new")
    public ModelAndView newVehicle() {
        return resiliencyHelper.executeResilient(() -> {
            // get customerlist
            var customers = customerManagementApi.getCustomers();

            var model = new VehicleManagementNewViewModel();
            model.setVehicle(new Vehicle());
            model.setCustomers(customers.stream()
                    .map(c -> new SelectListItem(c.getCustomerId(), c.getName()))
                    .toList());
            return newView(model, ModelState.empty());
        }, offlineView());
    }

    /**
     * Known issue: when the form is invalid, the New view is shown again <b>without</b> the owner list (it is
     * not repopulated), so the owner select is empty.
     */
    @PostMapping("/register")
    public ModelAndView register(@Valid @ModelAttribute("model") VehicleManagementNewViewModel inputModel,
            BindingResult bindingResult, HttpServletRequest request) {
        ModelState modelState = ModelState.from(request.getParameterMap(), bindingResult);
        if (modelState.isValid()) {
            return resiliencyHelper.executeResilient(() -> {
                RegisterVehicle command = RegisterVehicle.createFrom(inputModel);
                vehicleManagementApi.registerVehicle(command);
                return new ModelAndView("redirect:/vehiclemanagement");
            }, offlineView());
        } else {
            return newView(inputModel, modelState);
        }
    }

    @GetMapping("/error")
    public String error() {
        return "error";
    }

    private static ModelAndView newView(VehicleManagementNewViewModel model, ModelState modelState) {
        return new ModelAndView("vehiclemanagement/new", "model", model).addObject("modelState", modelState);
    }

    private static ModelAndView offlineView() {
        return new ModelAndView("vehiclemanagement/offline", "model", new VehicleManagementOfflineViewModel());
    }
}
