# TradeSettle – Trade Settlement & Portfolio Platform

## What this project is
A simplified stock-exchange style trade settlement and portfolio platform, inspired by real
NSE settlement workflows. Users place buy/sell trades, view their portfolio and P&L, and an
end-of-day (EOD) settlement batch calculates net obligations and statutory charges per client
using a multithreaded engine.

This is a portfolio project for Java backend / full-stack interviews. The owner must be able
to explain every line, so clarity beats cleverness.

## Tech stack
- Java 21, Spring Boot 4.x (Spring Framework 7), Maven
  - Switched from the originally planned 3.x on Day 1 because Spring Initializr no longer
    generates 3.x projects. Things that differ from 3.x and may surprise you:
    - Starter artifact names changed, e.g. `spring-boot-starter-webmvc` (not `-web`),
      `spring-boot-starter-flyway` (not a separate `org.flywaydb` starter only).
    - No single `spring-boot-starter-test`; test support is split into per-module
      `*-test` starters (`spring-boot-starter-webmvc-test`, `-data-jpa-test`, etc.).
    - springdoc-openapi needs the 3.x line (`springdoc-openapi-starter-webmvc-ui:3.2.1`),
      not 2.x — 2.x targets Spring Framework 6 and is not Boot-4 compatible.
- Spring Web, Spring Data JPA (Hibernate), Spring Validation, Spring Security (JWT)
- PostgreSQL (via Docker), Flyway for schema migrations
- Redis for caching (added on Day 4)
- springdoc-openapi (Swagger UI)
- JUnit 5, Mockito, AssertJ, Spring Boot Test, Testcontainers
- Docker + docker-compose, GitHub Actions for CI/CD
- Frontend: React + Vite (in /frontend, added on Day 5)

## Project structure
```
tradesettle/
├── backend/
│   └── src/main/java/com/tradesettle/
│       ├── config/        # Security, OpenAPI, async/executor, cache config
│       ├── controller/    # REST controllers only – no business logic
│       ├── service/       # Business logic (interfaces + impl)
│       ├── settlement/    # EOD settlement engine (multithreaded)
│       ├── charges/       # Statutory charge calculators
│       ├── repository/    # Spring Data JPA repositories
│       ├── entity/        # JPA entities
│       ├── dto/           # Request/response records
│       ├── mapper/        # Entity <-> DTO mapping
│       └── exception/     # Custom exceptions + @RestControllerAdvice
├── frontend/
├── docker-compose.yml
└── .github/workflows/
```

## Domain model
- **User** – id, name, email, password hash, role (CLIENT, ADMIN)
- **Instrument** – id, symbol (e.g. INFY), name, ISIN, last price
- **Trade** – id, user, instrument, side (BUY/SELL), quantity, price, trade type
  (DELIVERY/INTRADAY), trade date, status (PENDING/SETTLED/FAILED)
- **Holding** – user, instrument, quantity, average buy price
- **SettlementRun** – id, settlement date, status, trades processed, started/finished time, duration ms
- **ClientObligation** – settlement run, user, total buy value, total sell value, net amount,
  STT, brokerage, exchange charges, SEBI fee, GST, stamp duty, total charges, net payable/receivable

## Business rules
- ALWAYS use `BigDecimal` for money and prices. Never `double`/`float`.
  Use `RoundingMode.HALF_UP`, scale 2 for final amounts.
- All charge rates live in `application.yml` under `tradesettle.charges.*` and are bound with
  `@ConfigurationProperties`. They are simplified/illustrative – never hardcode rates in code.
- Charges (simplified):
  - STT: delivery on buy and sell; intraday on sell side only
  - Brokerage: flat per order or % of turnover, whichever is lower (configurable)
  - Exchange transaction charges and SEBI fee: % of turnover
  - GST: 18% on (brokerage + exchange charges + SEBI fee)
  - Stamp duty: buy side only
- Each charge type is its own class implementing a `ChargeCalculator` interface
  (Strategy pattern) so new charges can be added without touching existing code.
- Selling more than the held quantity (delivery) must be rejected with a clear error.
- Settlement of a date can run only once; re-running must be rejected (idempotent).

## Settlement engine (core interview topic)
- Load all PENDING trades for the date, group them by user, and process each user's
  trades as a separate task on a fixed-size `ExecutorService` (pool size configurable).
- Use `CompletableFuture` to collect results; one client's failure must not stop the others
  (mark that client's trades FAILED, log, continue).
- Shut down executors properly. Explain thread-safety choices in comments.
- Provide a sequential mode too, so performance can be compared and logged.

## Coding conventions
- Constructor injection only (no field `@Autowired`). Use Lombok sparingly (`@Getter`,
  `@RequiredArgsConstructor`); DTOs are Java `record`s.
- Controllers return DTOs, never entities. Validate requests with Jakarta Validation.
- All errors go through a global `@RestControllerAdvice` returning a consistent error JSON.
- Use SLF4J logging; no `System.out.println`.
- Keep methods small; add short comments explaining *why*, not *what*.

## Testing rules
- Every service class gets unit tests (JUnit 5 + Mockito). Charge calculators get
  thorough tests including edge cases (zero quantity, intraday vs delivery, rounding).
- Controllers: `@WebMvcTest`. Repositories: `@DataJpaTest`.
- Integration tests use Testcontainers PostgreSQL.
- Test names: `methodName_condition_expectedResult`.
- Run `mvn test` after each feature; do not move on with failing tests.

## How to work with me (Claude)
- Plan first: before writing code for a feature, list the files you will create/change
  and wait for my OK.
- Work in small steps – one feature at a time. Do not build ahead of the current day's plan.
- Do not add new dependencies without telling me why.
- After finishing a feature, explain the key design decisions and list 3 interview
  questions someone could ask about it, with short answers.
- Suggest a clear git commit message after each feature (conventional commits:
  `feat:`, `fix:`, `test:`, `chore:`, `docs:`).

## Commands
- Start database: `docker compose up -d postgres`
- Run backend: `cd backend && mvn spring-boot:run`
- Run tests: `cd backend && mvn test`
- Swagger UI: http://localhost:8080/swagger-ui.html
