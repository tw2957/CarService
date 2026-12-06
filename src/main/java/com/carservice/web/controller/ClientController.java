package com.carservice.web.controller;

import com.carservice.domain.Client;
import com.carservice.service.CarService;
import com.carservice.web.dto.ClientResponse;
import com.carservice.web.dto.CreateClientRequest;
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
@RequestMapping("/api/clients")
public class ClientController {
    private final CarService carService;
    private final CarServiceWebMapper mapper;

    public ClientController(CarService carService, CarServiceWebMapper mapper) {
        this.carService = carService;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<ClientResponse> createClient(@Valid @RequestBody CreateClientRequest request) {
        Client created = carService.registerClient(mapper.toDomain(request));
        ClientResponse response = mapper.toResponse(created);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{id}")
                        .buildAndExpand(response.id())
                        .toUri())
                .body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ClientResponse> getClient(@PathVariable long id) {
        return ResponseEntity.ok(mapper.toResponse(carService.getClient(id)));
    }
}
