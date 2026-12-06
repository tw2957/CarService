# Car Service

Car Service is a Spring Boot REST application for managing clients, cars, mechanics, repair jobs, repair orders, order lifecycles, and pricing.

## Requirements

- JDK 21 or newer
- Maven 3.9 or newer
- PostgreSQL 18

## Start the database and application

Prerequisites:

- JDK 21
- Maven
- Docker 18+ with `docker compose`

Start PostgreSQL 18:

```bash
docker compose up -d
docker compose ps
```

Start the REST application in another terminal:

```bash
mvn spring-boot:run
```

The application listens at `http://localhost:8080`. Flyway applies the database migrations at startup. The Docker volume is mounted at `/var/lib/postgresql`; when upgrading from an older PostgreSQL data format, remove the volume with `docker compose down -v` before starting the database again.

## List orders

`GET /api/orders` returns a `PageResponse` with `content`, `page`, `size`, `totalElements`, and `totalPages`. It accepts `page` (default `0`), `size` (default `20`), optional `status`, and `sort` values using `field,asc` or `field,desc` syntax. Sort fields are limited to `id`, `createdAt`, `status`, and `priority`; repeated `sort` parameters are allowed. Without a sort, orders are sorted by `createdAt` descending and then `id` descending. A requested size above 50 is clamped to 50. Negative pages, sizes below 1, and unsupported sort fields or directions return HTTP 400 with `application/problem+json`.

The order page query does not fetch the jobs collection. The jobs for the returned page are loaded together by a second query, so SQL statement count remains bounded as page size increases.

## Run the IntelliJ HTTP collection

Open `http/car-service.http` in IntelliJ IDEA, select the `local` environment from `http/http-client.env.json`, and use **Run all requests in file**. The collection stores generated resource IDs in HTTP-client global variables and runs its positive lifecycle and negative error scenarios in order. The invalid batch is followed by a GET request whose response handler asserts that no jobs were saved.

The collection uses the existing local database and unique VINs. If a prior run left duplicate demo VINs, reset the local database with `docker compose down -v`, then repeat the database and application startup steps.

Run the unit tests without a database:

```bash
mvn test -Dgroups=unit
```

## Running tests by level

Integration and E2E tests require Docker and use PostgreSQL 18 through Testcontainers.

```bash
mvn test
mvn test -Dgroups=unit
mvn test -Dgroups=integration
mvn test -Dgroups=e2e
```

E2E tests isolate themselves without database access: each test creates its own clients, cars, mechanics, and orders through the HTTP API, using unique names and generated 17-character VINs. Tests check list results by filtering for the IDs they created, so they do not depend on an empty database or run order. E2E tests must not use `@Transactional`: the application handles each HTTP request on a server worker thread in its own transaction, while a test transaction is bound to the test thread, so the server commits independently and the test transaction cannot roll those changes back.

Stop PostgreSQL:

```bash
docker compose down
```

To stop PostgreSQL and wipe the database data:

```bash
docker compose down -v
```

Run the full test suite:

```bash
mvn clean test
```

## Package structure

- `com.carservice.domain` — clients, cars, mechanics, repair jobs, repair orders, discounts, and domain rules.
- `com.carservice.domain.enums` — order status and priority enumerations.
- `com.carservice.service` — client/car/mechanic registry and application orchestration.
- `com.carservice.manager` — manager-layer persistence operations and domain-oriented queries.
- `com.carservice.repository` — Spring Data JPA repositories and report projections.
- `com.carservice.exception` — unchecked application and concurrency exceptions.
- `com.carservice.pricing` — immutable pricing values, pricing context, calculator, and pricing rules.
- `com.carservice.web.controller`, `com.carservice.web.dto`, `com.carservice.web.mapper`, and `com.carservice.web.error` — REST endpoints, API records, mapping, and RFC 9457 errors.
- `http` — IntelliJ HTTP Client requests and local environment configuration.
- `com.carservice.unit`, `com.carservice.integration`, and `com.carservice.e2e` — tagged JUnit 5 test levels; the integration and E2E tests share a PostgreSQL Testcontainers base.

## Class diagram

```mermaid
classDiagram
    class RepairOrderService
    class CarService
    class RepairOrderManager
    class CarManager
    class MechanicManager
    class ClientManager
    class RepairOrderRepository {
        <<interface>>
    }
    class CarRepository {
        <<interface>>
    }
    class ClientRepository {
        <<interface>>
    }
    class MechanicRepository {
        <<interface>>
    }
    class PricingRuleEngine
    class PricingRule {
        <<interface>>
    }
    class UrgentSurchargeRule
    class ClientDiscountRule
    class RepairOrder
    class RepairJob
    class Car
    class Mechanic
    class Client
    class CorporateClient

    RepairOrderService --> RepairOrderManager
    RepairOrderService --> CarManager
    RepairOrderService --> MechanicManager
    CarService --> CarManager
    CarService --> ClientManager
    CarService --> MechanicManager
    RepairOrderManager --> RepairOrderRepository
    CarManager --> CarRepository
    ClientManager --> ClientRepository
    MechanicManager --> MechanicRepository
    RepairOrderService --> PricingRuleEngine
    PricingRuleEngine --> PricingRule
    PricingRule <|.. UrgentSurchargeRule
    PricingRule <|.. ClientDiscountRule
    RepairOrder --> RepairJob
    RepairOrder --> Car
    RepairOrder --> Mechanic
    CorporateClient --|> Client
```

## Design decisions

`RepairOrder` owns the order state, lifecycle transitions, assigned mechanic, jobs, and base total. It does not calculate commercial prices, discounts, or minimum-price adjustments.

`RepairOrderService` is the application layer. It loads orders through managers, invokes domain operations, calculates prices through `PricingRuleEngine`, and saves successful changes. Domain validation remains in the domain objects rather than being duplicated in the service.

## Concurrent order updates

`RepairOrder` uses JPA `@Version` optimistic locking. When Hibernate updates an order, it includes the version read with the entity in the `UPDATE ... WHERE version = ?` condition and increments the version on success. If another transaction has already updated that row, the condition matches no row; Spring reports an optimistic-locking failure, which `RepairOrderManager` translates to `ConcurrentOrderUpdateException`.

The application separates use cases from persistence access:

```text
Service (use cases and transaction boundaries)
        ↓
Manager (domain-oriented operations and persistence coordination)
        ↓
Repository (Spring Data JPA and @Query data access)
        ↓
PostgreSQL
```

Services depend on managers rather than repositories. Managers use Spring Data JPA repositories for persistence, while services decide how to handle missing entities.

The database schema is applied by Flyway in version order: V1 creates the core tables and constraints, V2 adds optimistic-locking order versions, and V3 adds a partial unique index allowing at most one `IN_PROGRESS` order per mechanic.

The pricing package is separate from the domain. `PriceBreakdown` represents parts and labor, `PricingContext` supplies commercial inputs, `PricingRule` transforms a breakdown, and `PricingRuleEngine` applies an ordered rule list followed by the minimum-price floor.

SOLID principles used:

- **SRP:** domain, application orchestration, persistence, and pricing have separate responsibilities.
- **OCP:** new pricing behavior can be added as a `PricingRule` without changing `PricingRuleEngine`.
- **DIP:** services depend on managers, and managers depend on repository interfaces.
- **Constructor injection:** services and managers receive their collaborators through constructors.

Interfaces are used where substitution is required: repository storage and pricing rules. Concrete value objects and domain entities do not have unnecessary interfaces.

The mechanic is the only resource assigned to an order. The project intentionally has no service bay.

## Pricing

The application configures rules in this order:

1. `UrgentSurchargeRule`
2. `ClientDiscountRule`
3. Minimum price floor in `PricingRuleEngine`

The minimum price is always applied last. Rule order matters for non-percentage rules such as a fixed fee: applying a fixed fee before a discount discounts the fee, while applying it after a discount does not. Pure percentage multipliers commute mathematically, so urgent surcharge and discounts produce the same result in either order for exact arithmetic; intermediate scale-2 rounding can still make order observable for some values.

To add a new pricing rule, implement `PricingRule`:

```java
PricingRule fixedFee = (current, context) ->
        current.withLabor(current.labor().add(new BigDecimal("15.00")));
```

Pass the new rule in the list supplied to `PricingRuleEngine`; the engine itself does not need to change.

## Missing orders

`RepairOrderManager.findById(id)` returns `Optional.empty()` when no order exists. `RepairOrderService.getOrder(id)` converts that result into `OrderNotFoundException` with the message `Repair order #<id> was not found`.

## Tests

The test suite covers domain invariants, base totals, pricing rules and calculator behavior, repository behavior, application-service transitions, persistence interactions, pricing, and failure-state preservation. Tests use JUnit 5 and Mockito.
