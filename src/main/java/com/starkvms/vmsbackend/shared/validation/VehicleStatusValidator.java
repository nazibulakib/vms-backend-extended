package com.starkvms.vmsbackend.shared.validation;

import com.starkvms.vmsbackend.domain.model.VehicleStatus;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class VehicleStatusValidator implements ConstraintValidator<ValidVehicleStatus, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            // Let @NotBlank report the missing/blank field error.
            return true;
        }
        try {
            VehicleStatus.parse(value);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
