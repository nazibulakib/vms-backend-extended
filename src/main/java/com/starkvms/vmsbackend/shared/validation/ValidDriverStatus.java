package com.starkvms.vmsbackend.shared.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = DriverStatusValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidDriverStatus {

    String message() default "Driver status must be one of: ACTIVE, INACTIVE";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
