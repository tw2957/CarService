package com.carservice.exception;

public class CarNotFoundException extends RuntimeException {
    public CarNotFoundException(long id) {
        super("Car #" + id + " was not found");
    }

    public CarNotFoundException(String vin) {
        super("Car with VIN '" + vin + "' was not found");
    }
}
