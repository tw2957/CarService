package com.carservice.exception;

public class ConcurrentOrderUpdateException extends RuntimeException {
    public ConcurrentOrderUpdateException(long orderId, Throwable cause) {
        super("Repair order #" + orderId
                + " was updated by another transaction; reload it and retry", cause);
    }
}
