package nl.pitstop.webapp.controllers;

import java.beans.PropertyEditorSupport;

import org.springframework.util.StringUtils;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;

/**
 * Binds an empty or whitespace-only form value as {@code null}, so {@code @NotNull} means "required", and
 * {@code @Pattern}/{@code @EmailAddress} skip a missing value.
 *
 * <p>Unlike Spring's {@code StringTrimmerEditor}, a non-blank value is kept as is (not trimmed).
 */
@ControllerAdvice
class FormBindingAdvice {

    @InitBinder
    void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new EmptyStringToNullEditor());
    }

    static class EmptyStringToNullEditor extends PropertyEditorSupport {

        @Override
        public void setAsText(String text) {
            setValue(StringUtils.hasText(text) ? text : null);
        }

        @Override
        public String getAsText() {
            Object value = getValue();
            return value == null ? "" : value.toString();
        }
    }
}
