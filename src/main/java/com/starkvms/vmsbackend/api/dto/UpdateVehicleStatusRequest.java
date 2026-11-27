package com.starkvms.vmsbackend.api.dto;

import com.starkvms.vmsbackend.shared.validation.ValidVehicleStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateVehicleStatusRequest(
        @NotBlank(message = "Status is required")
        @Size(max = 64, message = "Status must be 64 characters or fewer")
        @ValidVehicleStatus
        String status) {
}
