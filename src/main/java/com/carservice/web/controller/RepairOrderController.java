package com.carservice.web.controller;

import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.service.RepairOrderService;
import com.carservice.web.dto.AddJobRequest;
import com.carservice.web.dto.AddJobsRequest;
import com.carservice.web.dto.AssignMechanicRequest;
import com.carservice.web.dto.CreateOrderRequest;
import com.carservice.web.dto.JobResponse;
import com.carservice.web.dto.OrderResponse;
import com.carservice.web.dto.OrderPageRequest;
import com.carservice.web.dto.PageResponse;
import com.carservice.web.dto.PriceResponse;
import com.carservice.web.mapper.CarServiceWebMapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class RepairOrderController {
    private final RepairOrderService repairOrderService;
    private final CarServiceWebMapper mapper;
    private final int maxPageSize;

    public RepairOrderController(
            RepairOrderService repairOrderService,
            CarServiceWebMapper mapper,
            @Value("${spring.data.web.pageable.max-page-size:50}") int maxPageSize
    ) {
        this.repairOrderService = repairOrderService;
        this.mapper = mapper;
        this.maxPageSize = maxPageSize;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        OrderResponse response = mapper.toResponse(
                repairOrderService.createOrder(request.vin(), request.priority())
        );
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{id}")
                        .buildAndExpand(response.id())
                        .toUri())
                .body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getOrder(@PathVariable long id) {
        return ResponseEntity.ok(mapper.toResponse(repairOrderService.getOrder(id)));
    }

    @GetMapping
    public ResponseEntity<PageResponse<OrderResponse>> getOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam MultiValueMap<String, String> queryParameters,
            @RequestParam(required = false) OrderStatus status
    ) {
        String[] sort = queryParameters.getOrDefault("sort", List.of()).toArray(String[]::new);
        Pageable pageable = OrderPageRequest.toPageable(page, size, sort, maxPageSize);
        Page<RepairOrder> orders = repairOrderService.getOrders(pageable, status);
        return ResponseEntity.ok(new PageResponse<>(
                orders.getContent().stream().map(mapper::toResponse).toList(),
                orders.getNumber(),
                orders.getSize(),
                orders.getTotalElements(),
                orders.getTotalPages()
        ));
    }

    @GetMapping("/{id}/price")
    public ResponseEntity<PriceResponse> getPrice(@PathVariable long id) {
        return ResponseEntity.ok(mapper.toResponse(
                repairOrderService.calculateBasePrice(id),
                repairOrderService.calculateFinalPrice(id)
        ));
    }

    @GetMapping("/{orderId}/jobs")
    public ResponseEntity<List<JobResponse>> getJobs(@PathVariable long orderId) {
        return ResponseEntity.ok(
                repairOrderService.getJobs(orderId).stream().map(mapper::toResponse).toList()
        );
    }

    @GetMapping("/{orderId}/jobs/{jobId}")
    public ResponseEntity<JobResponse> getJob(
            @PathVariable long orderId,
            @PathVariable long jobId
    ) {
        return ResponseEntity.ok(mapper.toResponse(repairOrderService.getJob(orderId, jobId)));
    }

    @PostMapping("/{orderId}/jobs")
    public ResponseEntity<JobResponse> addJob(
            @PathVariable long orderId,
            @Valid @RequestBody AddJobRequest request
    ) {
        JobResponse response = mapper.toResponse(
                repairOrderService.addJob(orderId, mapper.toDomain(request))
        );
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{jobId}")
                        .buildAndExpand(response.id())
                        .toUri())
                .body(response);
    }

    @PostMapping("/{orderId}/jobs/batch")
    public ResponseEntity<List<JobResponse>> addJobs(
            @PathVariable long orderId,
            @Valid @RequestBody AddJobsRequest request
    ) {
        List<JobResponse> createdJobs = repairOrderService.addJobs(orderId, mapper.toJobRequests(request)).stream()
                .map(mapper::toResponse)
                .toList();
        return ResponseEntity.status(HttpStatus.CREATED).body(createdJobs);
    }

    @PostMapping("/{orderId}/jobs/{jobId}/complete")
    public ResponseEntity<JobResponse> completeJob(
            @PathVariable long orderId,
            @PathVariable long jobId
    ) {
        return ResponseEntity.ok(mapper.toResponse(repairOrderService.completeJob(orderId, jobId)));
    }

    @PostMapping("/{id}/diagnose")
    public ResponseEntity<OrderResponse> diagnose(@PathVariable long id) {
        return ResponseEntity.ok(mapper.toResponse(repairOrderService.diagnose(id)));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<OrderResponse> approve(@PathVariable long id) {
        return ResponseEntity.ok(mapper.toResponse(repairOrderService.approve(id)));
    }

    @PostMapping("/{id}/assign-mechanic")
    public ResponseEntity<OrderResponse> assignMechanic(
            @PathVariable long id,
            @Valid @RequestBody AssignMechanicRequest request
    ) {
        return ResponseEntity.ok(mapper.toResponse(
                repairOrderService.assignMechanic(id, request.mechanicId())
        ));
    }

    @PostMapping("/{id}/start")
    public ResponseEntity<OrderResponse> start(@PathVariable long id) {
        return ResponseEntity.ok(mapper.toResponse(repairOrderService.startProgress(id)));
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<OrderResponse> complete(@PathVariable long id) {
        return ResponseEntity.ok(mapper.toResponse(repairOrderService.complete(id)));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<Void> cancel(@PathVariable long id) {
        repairOrderService.cancel(id);
        return ResponseEntity.noContent().build();
    }
}
