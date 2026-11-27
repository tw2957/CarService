package com.carservice.exception;

public class RepairJobNotFoundException extends RuntimeException {
    public RepairJobNotFoundException(long id) {
        super("Repair job #" + id + " was not found");
    }
}
