package com.carservice.exception;

public class DuplicateVinException extends RuntimeException {
    public DuplicateVinException(String vin) {
        super("A car with VIN '" + vin + "' is already registered");
    }

    public DuplicateVinException(String vin, Throwable cause) {
        super("A car with VIN '" + vin + "' is already registered", cause);
    }
}
