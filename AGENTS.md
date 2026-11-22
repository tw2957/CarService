# Project rules
- Java 21, Maven, Spring Boot 4.1.x (never below 4), Spring Data JPA, PostgreSQL 16 in Docker (docker-compose.yml in repo root), Flyway, JUnit 5 + Mockito, Testcontainers.
- Constructor injection only. No field @Autowired. No Lombok.
- Schema is created ONLY by Flyway migrations (spring.jpa.hibernate.ddl-auto=validate). Never edit an already applied migration; add a new V<n>__*.sql.
- JPA entities: non-final classes and fields, protected no-arg constructor, equals/hashCode by id, all associations LAZY, enums as @Enumerated(STRING), money as BigDecimal NUMERIC(12,2).
- Never use Linked* maps. All processing of lists/sets uses Stream API (no for/while loops over collections).
- Business rules stay in the domain model; services orchestrate and own transactions.
- Keep all existing unit tests working without a database.
- Do not commit. After changes, run `mvn clean test` and report the result.