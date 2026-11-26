package nl.pitstop.webapp.controllers;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import nl.pitstop.webapp.commands.RegisterCustomer;
import nl.pitstop.webapp.models.Customer;
import nl.pitstop.webapp.restclients.CustomerManagementApi;
import nl.pitstop.webapp.viewmodels.CustomerManagementDetailsViewModel;
import nl.pitstop.webapp.viewmodels.CustomerManagementNewViewModel;
import nl.pitstop.webapp.viewmodels.CustomerManagementOfflineViewModel;
import nl.pitstop.webapp.viewmodels.CustomerManagementViewModel;

/**
 * Customer management: overview, details and registration. Routes are lowercase.
 */
@Controller
@RequestMapping("/customermanagement")
public class CustomerManagementController {

    private static final Logger log = LoggerFactory.getLogger(CustomerManagementController.class);

    private final CustomerManagementApi customerManagementApi;
    private final ResiliencyHelper resiliencyHelper;

    public CustomerManagementController(CustomerManagementApi customerManagementApi) {
        this.customerManagementApi = customerManagementApi;
        this.resiliencyHelper = new ResiliencyHelper(log);
    }

    @GetMapping({"", "/index"})
    public ModelAndView index() {
        return resiliencyHelper.executeResilient(() -> {
            var model = new CustomerManagementViewModel(customerManagementApi.getCustomers());
            return new ModelAndView("customermanagement/index", "model", model);
        }, offlineView());
    }

    /**
     * The id comes from the route ({@code /details/{id}}, the form the pages link to) or from the query string.
     * Known issue: an unknown id gives a {@code null} customer; the view then fails while rendering (outside the
     * resiliency helper), which shows the error page.
     */
    @GetMapping({"/details", "/details/{id}"})
    public ModelAndView details(@PathVariable(name = "id", required = false) String routeId,
            @RequestParam(name = "id", required = false) String queryId) {
        String id = routeId != null ? routeId : queryId;
        return resiliencyHelper.executeResilient(() -> {
            var model = new CustomerManagementDetailsViewModel(customerManagementApi.getCustomerById(id));
            return new ModelAndView("customermanagement/details", "model", model);
        }, offlineView());
    }

    @GetMapping("/new")
    public ModelAndView newCustomer() {
        var model = new CustomerManagementNewViewModel();
        model.setCustomer(new Customer());
        return newView(model, ModelState.empty());
    }

    @PostMapping("/register")
    public ModelAndView register(@Valid @ModelAttribute("model") CustomerManagementNewViewModel inputModel,
            BindingResult bindingResult, HttpServletRequest request) {
        ModelState modelState = ModelState.from(request.getParameterMap(), bindingResult);
        if (modelState.isValid()) {
            return resiliencyHelper.executeResilient(() -> {
                RegisterCustomer command = RegisterCustomer.createFrom(inputModel);
                customerManagementApi.registerCustomer(command);
                return new ModelAndView("redirect:/customermanagement");
            }, offlineView());
        } else {
            return newView(inputModel, modelState);
        }
    }

    private static ModelAndView newView(CustomerManagementNewViewModel model, ModelState modelState) {
        return new ModelAndView("customermanagement/new", "model", model).addObject("modelState", modelState);
    }

    private static ModelAndView offlineView() {
        return new ModelAndView("customermanagement/offline", "model", new CustomerManagementOfflineViewModel());
    }
}
