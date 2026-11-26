package nl.pitstop.webapp.controllers;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;

import nl.pitstop.webapp.viewmodels.WorkshopManagementNewViewModel;

class ModelStateTest {

    @Test
    void formFieldName_CapitalizesEverySegment() {
        assertThat(ModelState.formFieldName("customer.name")).isEqualTo("Customer.Name");
        assertThat(ModelState.formFieldName("selectedCustomerId")).isEqualTo("SelectedCustomerId");
    }

    @Test
    void empty_IsValid_AndShowsTheModelValue() {
        assertThat(ModelState.empty().isValid()).isTrue();
        assertThat(ModelState.empty().value("Customer.Name", "Jan")).isEqualTo("Jan");
        assertThat(ModelState.empty().value("Customer.Name", null)).isEmpty();
    }

    @Test
    void from_PostedValuesWin_AndABindingFailureGetsTheBindingMessageWithTheDisplayName() {
        var target = new WorkshopManagementNewViewModel();
        var bindingResult = new BeanPropertyBindingResult(target, "model");
        bindingResult.addError(new FieldError("model", "startTime", "abc", true, null, null, "typeMismatch"));
        bindingResult.addError(new FieldError("model", "startTime", "abc", false, null, null, "later, ignored"));
        bindingResult.addError(new FieldError("model", "description", null, false, null, null,
                "The Description field is required."));

        ModelState state = ModelState.from(Map.of("StartTime", new String[] {"abc"}), bindingResult);

        assertThat(state.isValid()).isFalse();
        assertThat(state.value("StartTime", "08:00")).isEqualTo("abc");
        assertThat(state.error("StartTime")).isEqualTo("The value 'abc' is not valid for Start Time.");
        assertThat(state.error("Description")).isEqualTo("The Description field is required.");
        assertThat(state.hasError("EndTime")).isFalse();
        assertThat(state.error("EndTime")).isEmpty();
    }
}
