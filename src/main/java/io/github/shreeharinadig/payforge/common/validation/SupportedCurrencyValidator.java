package io.github.shreeharinadig.payforge.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Set;

public class SupportedCurrencyValidator implements ConstraintValidator<SupportedCurrency, String> {

    private static final Set<String> SUPPORTED = Set.of("INR", "USD");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // By convention null is valid here. @NotBlank decides whether a value is required,
        // which lets PATCH leave the field out.
        return value == null || SUPPORTED.contains(value);
    }
}
