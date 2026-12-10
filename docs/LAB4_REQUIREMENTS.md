# Lab 4 requirements (REST API and multi-level testing)
REST
- R1  Business rules stay in the domain model and services. A controller only accepts the request, calls a service and builds the HTTP response.
- R2  Resources: clients, cars, mechanics, orders, jobs of an order.
- R3  For every resource: create and get by id (jobs: GET /api/orders/{id}/jobs and GET /api/orders/{id}/jobs/{jobId}).
- R4  List of orders with filter by status.
- R5  Add a job to an order and batch add jobs (all-or-nothing).
- R6  Mark a job completed.
- R7  Order state transitions are separate POST actions (diagnose, approve, assign-mechanic, start, complete, cancel). PUT/PATCH/DELETE status and any generic "set status" are forbidden (same reason as setStatus in lab 1).
- R8  DTOs (records) for input and output. JPA entities are never returned or accepted by controllers.
- R9  DTO <-> domain conversion is done in a separate mapper component.
- R10 Bean Validation (@Valid, @NotBlank, @NotNull, @PositiveOrZero ...) AND domain invariants: both levels must work.
- R11 201 Created on creation, 200 OK for successful get/action, 204 No Content when there is no body.
  Errors
- R12 One @RestControllerAdvice with ProblemDetail (RFC 9457): status, short title, detail (violated rule); validation errors list the invalid fields.
- R13 400 invalid input; 404 missing resource; business-rule violation or forbidden transition: 409 Conflict (chosen, justified in docs/API_ERRORS.md); duplicate VIN: 409.
- R14 No internal details (stack trace, SQL, class names) in responses.
  Demo
- R15 The CommandLineRunner demo is replaced by an HTTP collection (.http, IntelliJ) with positive and negative lab-1 scenarios: register client and car; full order lifecycle with price calculation; approve an empty order; start without a mechanic; assign a busy mechanic; modify a completed order; forbidden transition.
  Tests
- R16 Keep all unit tests of previous labs.
- R17 Three levels (unit, integration, E2E), each in its own package AND tagged, runnable separately.
- R18 Unit level: repeated invalid-data cases are parameterized tests.
- R19 Integration level: real PostgreSQL in Testcontainers; schema created by the same Flyway migrations as in the app (never H2).
- R20 Integration examples: (a) transactions: complete() saves status, completion time and final price; a failure in batch adding saves no job of the batch; (b) full web request (@SpringBootTest + MockMvc) through controller, service and DB: check the response AND the DB state afterwards, including NO changes after a rejected operation.
- R21 E2E level: @SpringBootTest(webEnvironment = RANDOM_PORT), the test talks only HTTP (RestAssured or RestTestClient). Forbidden: injecting application beans, touching repositories. Data is created and checked only through the API.
- R22 E2E scenarios: (a) full lifecycle: register client, car, mechanic -> create order -> add jobs -> approve -> start -> complete jobs and order -> check final price; (b) negative: assigning a busy mechanic to another active order returns the expected status and a ProblemDetail, and the state of both orders is unchanged.
- R23 Tests are independent and reproducible in any order. Document how data isolation is achieved and why @Transactional on an E2E test does not roll back changes made by the server.
  Advanced
- R24 Pagination and sorting (Pageable) of the orders list with a page-size limit; boundary values tested.
  Common
- R25 All functional requirements of labs 1-3 keep working.
- R26 Java, Maven, Spring Boot 4 (Web MVC, Validation, Data JPA), PostgreSQL, Flyway, JUnit 5, Mockito, Testcontainers, RestAssured or RestTestClient. Docker is required for integration tests.
- R27 README: how to run the application, the database and EACH test level separately
- R28 Job creation and completion controllers return the affected job(s) returned by their service methods; the HTTP collection generates unique registration data for each run.
