package com.starkvms.vmsbackend.shared.validation;

import com.starkvms.vmsbackend.domain.model.DriverStatus;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class DriverStatusValidator implements ConstraintValidator<ValidDriverStatus, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return true;
        }
        try {
            DriverStatus.parse(value);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
