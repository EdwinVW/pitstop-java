package nl.pitstop.webapp.controllers;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.util.ReflectionUtils;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;

import nl.pitstop.webapp.validation.Display;

/**
 * What a re-rendered form needs: the posted ("attempted") values and the first validation message per field,
 * both keyed by the form field name ({@code Customer.Name}, {@code StartTime}, ...). The templates use it as
 * {@code modelState}.
 *
 * <p>Why not Thymeleaf's {@code th:field}/{@code #fields}: those use Spring's property paths
 * ({@code customer.name}) as the {@code name} and {@code id} of the inputs, while the pages (and the UI test,
 * which fills {@code [name="Customer.Name"]}) need the capitalized names. Spring binds those names fine (its
 * property lookup also tries the decapitalized name), but its errors are keyed by property path.
 *
 * <p>Behavior:
 * <ul>
 *   <li>an input shows the posted value when the form is re-rendered after a POST (also a value that could not
 *       be bound, such as "abc" for a time), and the model's value otherwise;</li>
 *   <li>a field shows its first error; a value that cannot be converted gives the binding message
 *       "The value 'x' is not valid for &lt;display name&gt;."</li>
 * </ul>
 */
public final class ModelState {

    private static final ModelState EMPTY = new ModelState(Map.of(), Map.of());

    private final Map<String, String> attemptedValues;
    private final Map<String, String> errors;

    private ModelState(Map<String, String> attemptedValues, Map<String, String> errors) {
        this.attemptedValues = attemptedValues;
        this.errors = errors;
    }

    /** The state of a form that was not posted (a GET): no attempted values, no errors. */
    public static ModelState empty() {
        return EMPTY;
    }

    /**
     * The state after a POST: the posted values ({@code request.getParameterMap()}) and the errors of the
     * binding and validation of the form model.
     */
    public static ModelState from(Map<String, String[]> postedValues, BindingResult bindingResult) {
        Map<String, String> attempted = new LinkedHashMap<>();
        postedValues.forEach((name, values) -> attempted.put(name, values.length > 0 ? values[0] : ""));

        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : bindingResult.getFieldErrors()) {
            // Binding failures are recorded before the validation errors, so they win (a field that could not
            // be bound is not validated any further).
            errors.putIfAbsent(formFieldName(error.getField()), message(error, bindingResult.getTarget()));
        }
        return new ModelState(attempted, errors);
    }

    /** {@code true} when no field has an error. */
    public boolean isValid() {
        return errors.isEmpty();
    }

    /** The posted value of the field, or {@code modelValue} when the field was not posted; never {@code null}. */
    public String value(String fieldName, Object modelValue) {
        if (attemptedValues.containsKey(fieldName)) {
            return attemptedValues.get(fieldName);
        }
        return modelValue == null ? "" : modelValue.toString();
    }

    public boolean hasError(String fieldName) {
        return errors.containsKey(fieldName);
    }

    /** The first error message of the field, or an empty string. */
    public String error(String fieldName) {
        return errors.getOrDefault(fieldName, "");
    }

    /** {@code customer.name} (a Spring property path) → {@code Customer.Name} (the form field name). */
    static String formFieldName(String field) {
        String[] segments = field.split("\\.");
        for (int i = 0; i < segments.length; i++) {
            segments[i] = StringUtils.capitalize(segments[i]);
        }
        return String.join(".", segments);
    }

    private static String message(FieldError error, Object target) {
        if (!error.isBindingFailure()) {
            return error.getDefaultMessage();
        }
        return "The value '" + error.getRejectedValue() + "' is not valid for "
                + displayName(target, error.getField()) + ".";
    }

    /** The {@link Display} name of the (top-level) field, or else its form field name. */
    private static String displayName(Object target, String field) {
        String propertyName = StringUtils.uncapitalize(field);
        Field javaField = target == null ? null : ReflectionUtils.findField(target.getClass(), propertyName);
        if (javaField != null && javaField.isAnnotationPresent(Display.class)) {
            return javaField.getAnnotation(Display.class).name();
        }
        return formFieldName(field);
    }
}
