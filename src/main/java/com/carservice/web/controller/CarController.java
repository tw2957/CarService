package com.carservice.web.controller;

import com.carservice.domain.Client;
import com.carservice.service.CarService;
import com.carservice.web.dto.CarResponse;
import com.carservice.web.dto.CreateCarRequest;
import com.carservice.web.mapper.CarServiceWebMapper;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/cars")
public class CarController {
    private final CarService carService;
    private final CarServiceWebMapper mapper;

    public CarController(CarService carService, CarServiceWebMapper mapper) {
        this.carService = carService;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<CarResponse> createCar(@Valid @RequestBody CreateCarRequest request) {
        Client owner = carService.getClient(request.ownerId());
        CarResponse response = mapper.toResponse(
                carService.registerCar(mapper.toDomain(request, owner))
        );
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{id}")
                        .buildAndExpand(response.id())
                        .toUri())
                .body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CarResponse> getCar(@PathVariable long id) {
        return ResponseEntity.ok(mapper.toResponse(carService.getCar(id)));
    }
}
