package nl.pitstop.webapp.validation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The display name of a form field.
 *
 * <p>The templates render labels as literal text, so this annotation is only read where the display name is
 * inserted into a message that is built at runtime:
 * the model-binding error "The value 'x' is not valid for &lt;display name&gt;." (see
 * {@link nl.pitstop.webapp.controllers.ModelState}). The required messages that contain the display
 * name are written out in the validation annotations instead.
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Display {

    String name();
}
