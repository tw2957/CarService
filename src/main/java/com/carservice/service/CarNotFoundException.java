package com.carservice.service;

public class CarNotFoundException extends RuntimeException {
    public CarNotFoundException(String vin) {
        super("Car with VIN '" + vin + "' was not found");
    }
}
