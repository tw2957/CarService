package com.carservice.web.mapper;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.ClientDiscount;
import com.carservice.domain.CorporateClient;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairJob;
import com.carservice.domain.RepairOrder;
import com.carservice.service.RepairOrderService;
import com.carservice.web.dto.AddJobRequest;
import com.carservice.web.dto.AddJobsRequest;
import com.carservice.web.dto.CarResponse;
import com.carservice.web.dto.ClientResponse;
import com.carservice.web.dto.CreateCarRequest;
import com.carservice.web.dto.CreateClientRequest;
import com.carservice.web.dto.CreateMechanicRequest;
import com.carservice.web.dto.CreateOrderRequest;
import com.carservice.web.dto.JobResponse;
import com.carservice.web.dto.MechanicResponse;
import com.carservice.web.dto.OrderResponse;
import com.carservice.web.dto.PriceResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

@Component
public class CarServiceWebMapper {
    private static final int MONEY_SCALE = 2;

    public Client toDomain(CreateClientRequest request) {
        if (request.companyName() == null
                && request.laborDiscountPercent() == null
                && request.partsDiscountPercent() == null) {
            return new Client(request.name(), request.phone(), request.email());
        }
        return new CorporateClient(
                request.name(),
                request.phone(),
                request.email(),
                request.companyName(),
                new ClientDiscount(request.laborDiscountPercent(), request.partsDiscountPercent())
        );
    }

    public Car toDomain(CreateCarRequest request, Client owner) {
        return new Car(request.vin(), request.brand(), request.model(), request.year(), owner);
    }

    public Mechanic toDomain(CreateMechanicRequest request) {
        return new Mechanic(request.name(), request.specialization());
    }

    public RepairOrder toDomain(CreateOrderRequest request, Car car, Instant createdAt) {
        return new RepairOrder(car, request.priority(), createdAt);
    }

    public RepairJob toDomain(AddJobRequest request) {
        return new RepairJob(request.description(), request.laborCost(), request.partsCost());
    }

    public List<RepairJob> toDomain(AddJobsRequest request) {
        return request.jobs().stream()
                .map(this::toDomain)
                .toList();
    }

    public List<RepairOrderService.JobRequest> toJobRequests(AddJobsRequest request) {
        return request.jobs().stream()
                .map(job -> new RepairOrderService.JobRequest(
                        job.description(),
                        job.laborCost(),
                        job.partsCost()
                ))
                .toList();
    }

    public ClientResponse toResponse(Client client) {
        if (client instanceof CorporateClient corporateClient) {
            ClientDiscount discount = corporateClient.getDiscount();
            return new ClientResponse(
                    client.getId(),
                    client.getName(),
                    client.getPhone(),
                    client.getEmail(),
                    corporateClient.getCompanyName(),
                    discount.getLaborPercent(),
                    discount.getPartsPercent()
            );
        }
        return new ClientResponse(
                client.getId(),
                client.getName(),
                client.getPhone(),
                client.getEmail(),
                null,
                null,
                null
        );
    }

    public CarResponse toResponse(Car car) {
        return new CarResponse(
                car.getId(),
                car.getVin(),
                car.getBrand(),
                car.getModel(),
                car.getYear(),
                car.getOwner().getId()
        );
    }

    public MechanicResponse toResponse(Mechanic mechanic) {
        return new MechanicResponse(
                mechanic.getId(),
                mechanic.getName(),
                mechanic.getSpecialization()
        );
    }

    public JobResponse toResponse(RepairJob job) {
        return new JobResponse(
                job.getId(),
                job.getDescription(),
                job.getLaborCost(),
                job.getPartsCost(),
                job.isCompleted()
        );
    }

    public OrderResponse toResponse(RepairOrder order) {
        Mechanic mechanic = order.getMechanic();
        return new OrderResponse(
                order.getId(),
                order.getCar().getVin(),
                order.getPriority(),
                order.getStatus(),
                mechanic == null ? null : mechanic.getId(),
                mechanic == null ? null : mechanic.getName(),
                order.getJobs().stream()
                        .map(this::toResponse)
                        .toList(),
                order.getCreatedAt(),
                order.getCompletedAt(),
                order.getFinalPrice()
        );
    }

    public PriceResponse toResponse(BigDecimal basePrice, BigDecimal finalPrice) {
        return new PriceResponse(toMoney(basePrice), toMoney(finalPrice));
    }

    private static BigDecimal toMoney(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }
}
