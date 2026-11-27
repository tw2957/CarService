package com.carservice.exception;

public final class OrderNotFoundException extends RuntimeException {
    public OrderNotFoundException(long id) {
        super("Repair order #" + id + " was not found");
    }
}
