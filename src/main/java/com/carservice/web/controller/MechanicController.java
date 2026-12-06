package com.carservice.web.controller;

import com.carservice.service.CarService;
import com.carservice.web.dto.CreateMechanicRequest;
import com.carservice.web.dto.MechanicResponse;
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
@RequestMapping("/api/mechanics")
public class MechanicController {
    private final CarService carService;
    private final CarServiceWebMapper mapper;

    public MechanicController(CarService carService, CarServiceWebMapper mapper) {
        this.carService = carService;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<MechanicResponse> createMechanic(
            @Valid @RequestBody CreateMechanicRequest request
    ) {
        MechanicResponse response = mapper.toResponse(
                carService.registerMechanic(mapper.toDomain(request))
        );
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{id}")
                        .buildAndExpand(response.id())
                        .toUri())
                .body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<MechanicResponse> getMechanic(@PathVariable long id) {
        return ResponseEntity.ok(mapper.toResponse(carService.getMechanic(id)));
    }
}
