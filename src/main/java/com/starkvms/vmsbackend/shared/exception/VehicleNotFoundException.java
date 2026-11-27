package com.starkvms.vmsbackend.shared.exception;

public class VehicleNotFoundException extends ResourceNotFoundException {

    public VehicleNotFoundException(Long id) {
        super("Vehicle with id " + id + " was not found.");
    }
}
