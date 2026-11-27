package com.starkvms.vmsbackend.api.dto;

import com.starkvms.vmsbackend.shared.validation.ValidDriverStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record DriverRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 120, message = "Full name must be 120 characters or fewer")
        String fullName,

        @NotBlank(message = "Phone number is required")
        @Size(max = 32, message = "Phone number must be 32 characters or fewer")
        @Pattern(regexp = "^[0-9+()\\-\\s]{6,32}$", message = "Enter a valid phone number (6-32 digits or +()- )")
        String phone,

        @NotBlank(message = "License number is required")
        @Size(max = 64, message = "License number must be 64 characters or fewer")
        String licenseNumber,

        LocalDate licenseExpiryDate,

        @NotBlank(message = "Status is required")
        @Size(max = 32, message = "Status must be 32 characters or fewer")
        @ValidDriverStatus
        String status,

        @Size(max = 500, message = "Notes must be 500 characters or fewer")
        String notes) {
}
