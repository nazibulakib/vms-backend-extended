package com.starkvms.vmsbackend.api.controller;

import com.starkvms.vmsbackend.api.dto.CreateMaintenanceRecordRequest;
import com.starkvms.vmsbackend.api.dto.MaintenanceHistoryResponse;
import com.starkvms.vmsbackend.api.dto.MaintenanceRecordResponse;
import com.starkvms.vmsbackend.application.service.MaintenanceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/vehicles/{vehicleId}/maintenance")
public class MaintenanceController {

    private final MaintenanceService maintenanceService;

    public MaintenanceController(MaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @GetMapping
    public MaintenanceHistoryResponse getHistory(@PathVariable Long vehicleId) {
        return maintenanceService.getHistory(vehicleId);
    }

    @PostMapping
    public ResponseEntity<MaintenanceRecordResponse> addRecord(
            @PathVariable Long vehicleId,
            @Valid @RequestBody CreateMaintenanceRecordRequest request) {
        MaintenanceRecordResponse saved = maintenanceService.createRecord(vehicleId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{recordId}")
                .buildAndExpand(saved.id())
                .toUri();
        return ResponseEntity.created(location).body(saved);
    }

    @DeleteMapping("/{recordId}")
    public ResponseEntity<Void> deleteRecord(@PathVariable Long vehicleId,
                                             @PathVariable Long recordId) {
        maintenanceService.deleteRecord(vehicleId, recordId);
        return ResponseEntity.noContent().build();
    }
}
