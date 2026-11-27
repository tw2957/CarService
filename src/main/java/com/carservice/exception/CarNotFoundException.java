package com.carservice.exception;

public class CarNotFoundException extends RuntimeException {
    public CarNotFoundException(String vin) {
        super("Car with VIN '" + vin + "' was not found");
    }
}
