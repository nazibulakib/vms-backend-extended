package com.starkvms.vmsbackend.api.controller;

import com.starkvms.vmsbackend.api.dto.AssignDriverRequest;
import com.starkvms.vmsbackend.api.dto.CreateVehicleRequest;
import com.starkvms.vmsbackend.api.dto.PagedResponse;
import com.starkvms.vmsbackend.api.dto.UpdateVehicleStatusRequest;
import com.starkvms.vmsbackend.api.dto.VehicleResponse;
import com.starkvms.vmsbackend.application.service.VehicleService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/vehicles")
public class VehicleController {

    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    @PostMapping
    public ResponseEntity<VehicleResponse> createVehicle(
            @Valid @RequestBody CreateVehicleRequest request) {
        VehicleResponse vehicle = vehicleService.registerVehicle(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(vehicle.id())
                .toUri();
        return ResponseEntity.created(location).body(vehicle);
    }

    @GetMapping
    public PagedResponse<VehicleResponse> listVehicles(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String expiryStatus,
            @RequestParam(required = false) Long driverId,
            @RequestParam(required = false) Boolean assigned,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "vehicleNumber") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir) {
        return vehicleService.listVehicles(
                search, status, expiryStatus, driverId, assigned, page, size, sortBy, sortDir);
    }

    @GetMapping("/{id}")
    public VehicleResponse getVehicle(@PathVariable Long id) {
        return vehicleService.getVehicle(id);
    }

    @PutMapping("/{id}")
    public VehicleResponse updateVehicle(@PathVariable Long id,
                                         @Valid @RequestBody CreateVehicleRequest request) {
        return vehicleService.updateVehicle(id, request);
    }

    @PatchMapping("/{id}/status")
    public VehicleResponse updateVehicleStatus(@PathVariable Long id,
                                               @Valid @RequestBody UpdateVehicleStatusRequest request) {
        return vehicleService.updateVehicleStatus(id, request);
    }

    @PutMapping("/{id}/driver")
    public VehicleResponse assignDriver(@PathVariable Long id,
                                        @Valid @RequestBody AssignDriverRequest request) {
        return vehicleService.assignDriver(id, request.driverId());
    }

    @DeleteMapping("/{id}/driver")
    public VehicleResponse unassignDriver(@PathVariable Long id) {
        return vehicleService.unassignDriver(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteVehicle(@PathVariable Long id) {
        vehicleService.deleteVehicle(id);
        return ResponseEntity.noContent().build();
    }
}
