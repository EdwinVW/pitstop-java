package nl.pitstop.webapp.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * The rule: {@code null} is valid (that is {@code @NotNull}'s job); otherwise the value must contain exactly one {@code @}, which is neither the
 * first nor the last character, and no carriage return or line feed.
 */
public class EmailAddressValidator implements ConstraintValidator<EmailAddress, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        if (value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0) {
            return false;
        }
        int index = value.indexOf('@');
        return index > 0 && index != value.length() - 1 && index == value.lastIndexOf('@');
    }
}
