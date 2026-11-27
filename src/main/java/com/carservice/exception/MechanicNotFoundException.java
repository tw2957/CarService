package com.carservice.exception;

public class MechanicNotFoundException extends RuntimeException {
    public MechanicNotFoundException(long id) {
        super("Mechanic #" + id + " was not found");
    }
}
