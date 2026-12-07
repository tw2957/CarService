# Car Service

Car Service is a Spring Boot REST application for managing clients, cars, mechanics, repair jobs, repair orders, order lifecycles, and pricing.

## Requirements

- JDK 21
- Maven 3.9 or newer
- Docker Engine 18+ with Docker Compose
- Spring Boot 4 (this project uses 4.1.3)
- PostgreSQL 18

## Start the database and application

Start the PostgreSQL 18 database from the repository root:

```bash
docker compose up -d
docker compose ps
```

The database listens on `localhost:5432` (`carservice` database; credentials are in `docker-compose.yml` and `src/main/resources/application.yml`). Start the REST application in another terminal:

```bash
mvn spring-boot:run
```

The application listens at `http://localhost:8080`. Flyway applies the database migrations at startup; Hibernate validates the migrated schema. The Docker volume is mounted at `/var/lib/postgresql`; when upgrading from an older PostgreSQL data format, remove the volume with `docker compose down -v` before starting the database again.

## HTTP endpoints

All endpoints are under `/api`. Resource creation returns `201 Created` with a `Location` header; successful reads and actions return `200 OK`, except cancellation, which returns `204 No Content`.

| Method | Path | Purpose |
| --- | --- | --- |
| `POST` / `GET` | `/api/clients` / `/api/clients/{id}` | Register a client / fetch a client |
| `POST` / `GET` | `/api/cars` / `/api/cars/{id}` | Register a car / fetch a car |
| `POST` / `GET` | `/api/mechanics` / `/api/mechanics/{id}` | Register a mechanic / fetch a mechanic |
| `POST` / `GET` | `/api/orders` / `/api/orders/{id}` | Create an order / fetch an order |
| `GET` | `/api/orders/{id}/price` | Calculate base and final prices |
| `GET` | `/api/orders/{id}/jobs` | List an order's jobs |
| `GET` | `/api/orders/{id}/jobs/{jobId}` | Fetch a job |
| `POST` | `/api/orders/{id}/jobs` | Add one job |
| `POST` | `/api/orders/{id}/jobs/batch` | Add jobs atomically |
| `POST` | `/api/orders/{id}/jobs/{jobId}/complete` | Complete a job |
| `POST` | `/api/orders/{id}/diagnose`, `/api/orders/{id}/approve`, `/api/orders/{id}/assign-mechanic`, `/api/orders/{id}/start`, `/api/orders/{id}/complete`, `/api/orders/{id}/cancel` | Perform an explicit order lifecycle action |

Validation and domain errors use RFC 9457 `application/problem+json` responses. The mapping is:

| Status | Meaning |
| --- | --- |
| `400 Bad Request` | Invalid request fields, parameters, unreadable bodies, or invalid domain values |
| `404 Not Found` | Requested resource does not exist |
| `409 Conflict` | Duplicate VIN, optimistic-lock or data-integrity conflict, invalid current-state transition, or another business rule conflict |
| `500 Internal Server Error` | Unexpected failure; clients receive generic details |

`409 Conflict` is used when a request may be valid by itself but conflicts with the resource's current state; retrying after that state changes may succeed. See [docs/API_ERRORS.md](docs/API_ERRORS.md) for the full mapping and rationale. Responses do not expose SQL, stack traces, or exception class names.

## List orders

`GET /api/orders` returns the custom `PageResponse` (`content`, `page`, `size`, `totalElements`, and `totalPages`), never Spring's `Page` JSON. Its parameters are:

| Parameter | Default | Rules |
| --- | --- | --- |
| `page` | `0` | Zero-based; values below 0 return `400` |
| `size` | `20` | Must be at least 1; values above 50 are clamped to 50 |
| `sort` | `createdAt,desc` then `id,desc` | Repeatable; fields: `id`, `createdAt`, `status`, `priority`; direction: `asc` or `desc`. If a custom sort omits `id`, `id,desc` is appended for stable ordering. |
| `status` | omitted | Optional filter: `CREATED`, `DIAGNOSED`, `APPROVED`, `IN_PROGRESS`, `COMPLETED`, or `CANCELLED` |

Unsupported sort fields or directions, negative pages, and sizes below 1 return HTTP 400 with `application/problem+json`.

The order page query does not fetch the jobs collection. The jobs for the returned page are loaded together by a second query, so SQL statement count remains bounded as page size increases.

## Run the IntelliJ HTTP collection

Start the database and application first. Open `http/car-service.http` in IntelliJ IDEA, select the `local` environment from `http/http-client.env.json`, and use **Run all requests in file**. The collection stores generated resource IDs in HTTP-client global variables and runs its positive lifecycle and negative error scenarios in order. The invalid batch is followed by a GET request whose response handler asserts that no jobs were saved.

The collection uses the existing local database and unique VINs. If a prior run left duplicate demo VINs, reset the local database with `docker compose down -v`, then repeat the database and application startup steps.

## Running tests by level

Each test level is in its own package and has a JUnit tag. Unit tests do not require a database. Integration and E2E tests require Docker and use PostgreSQL 18 through Testcontainers; migrations are applied by Flyway.

```bash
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

## Project layers

Dependencies flow inward through the application layers; controllers handle HTTP, services coordinate use cases, managers own persistence operations, repositories provide Spring Data access, and domain objects enforce business rules.

```text
web (controllers, DTOs, mappers, errors)
  -> service (application use cases)
    -> manager (domain-oriented persistence operations)
      -> repository (Spring Data JPA)
        -> domain (entities and business rules)
```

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
