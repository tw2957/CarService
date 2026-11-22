package com.carservice.service;

public class RepairJobNotFoundException extends RuntimeException {
    public RepairJobNotFoundException(long id) {
        super("Repair job #" + id + " was not found");
    }
}
