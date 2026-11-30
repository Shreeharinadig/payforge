package io.github.shreeharinadig.payforge.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Our own validation annotation. The value must be a currency PayForge supports.
 * The rule itself lives in {@link SupportedCurrencyValidator}.
 */
@Documented
@Constraint(validatedBy = SupportedCurrencyValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME) // must still exist while the app runs, so it can be read
public @interface SupportedCurrency {

    String message() default "must be one of: INR, USD";

    // Bean Validation requires these two on every constraint.
    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
