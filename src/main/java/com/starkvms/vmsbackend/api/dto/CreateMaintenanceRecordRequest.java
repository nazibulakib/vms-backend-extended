package com.starkvms.vmsbackend.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateMaintenanceRecordRequest(
        @NotNull(message = "Service date is required")
        @PastOrPresent(message = "Service date cannot be in the future")
        LocalDate serviceDate,

        @NotBlank(message = "Maintenance type is required")
        @Size(max = 100, message = "Maintenance type must be 100 characters or fewer")
        String maintenanceType,

        @NotNull(message = "Cost is required")
        @DecimalMin(value = "0.00", message = "Cost must be zero or greater")
        @Digits(integer = 10, fraction = 2, message = "Cost must have up to 10 digits and 2 decimal places")
        BigDecimal cost,

        @NotBlank(message = "Workshop or vendor is required")
        @Size(max = 150, message = "Workshop or vendor must be 150 characters or fewer")
        String vendor,

        @Size(max = 1000, message = "Notes must be 1000 characters or fewer")
        String notes) {
}
