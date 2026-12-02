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
- Spring Web, Spring Data JPA (Hibernate), Spring Validation
- Spring Security + `io.jsonwebtoken:jjwt` 0.12.6 for stateless JWT auth (Day 4) — a
  self-issued JWT against our own `User` table, not the OAuth2-resource-server stack,
  since there's no external identity provider involved.
- PostgreSQL (via Docker), Flyway for schema migrations
- Redis for caching (Day 4), via `spring-boot-starter-data-redis`
- springdoc-openapi (Swagger UI)
- JUnit 5, Mockito, AssertJ, Spring Boot Test, Testcontainers (Postgres + Redis), Awaitility
  (for asserting on `@Async` side effects without a fixed sleep)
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
│       ├── settlement/    # EOD settlement engine (multithreaded) + scheduler + contract notes
│       ├── charges/       # Statutory charge calculators
│       ├── security/      # JwtService, JwtAuthenticationFilter, 401/403 handlers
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
- **ContractNote** – settlement run, user, content (text summary of the obligation), created at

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

## Security (Day 4)
- Stateless JWT (`spring-boot-starter-security` + jjwt), no sessions, CSRF disabled — there's
  no session cookie for CSRF to forge against in a bearer-token API, so disabling it is
  correct, not a shortcut.
- `POST /api/auth/register` (creates a CLIENT) and `POST /api/auth/login` return
  `{ token, expiresAt, role }`. Wrong password and unknown email give the identical 401
  message, so a caller can't enumerate which emails are registered.
- `JwtAuthenticationFilter` puts a `JwtClaims(userId, email, role)` principal into the
  `SecurityContext`; controllers read it via `@AuthenticationPrincipal JwtClaims principal` —
  never trust a client-supplied user id (the old `X-User-Id` header is gone).
- Roles: `CLIENT`, `ADMIN`. A dev-only `ADMIN` user (`@Profile("dev")`) is seeded on startup
  from `tradesettle.security.admin.*`.
- 401/403 bodies match the same `ErrorResponse` shape as every other error
  (`RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`) — never Spring's default HTML/JSON.
- Endpoint access rules: see "Endpoint access" below.
- **Logging in from Swagger UI**: call `POST /api/auth/register` (or log in as the seeded
  admin — email/password from `tradesettle.security.admin.*`, defaults
  `admin@tradesettle.local` / `ChangeMe123!`), copy the `token` field from the response, click
  **Authorize** (top right), and paste just the token (no `Bearer ` prefix — Swagger adds it).

## Caching (Day 4)
- Redis (`docker-compose.yml` service `redis`, port 6379) via `spring-boot-starter-data-redis`.
- `RedisCacheManager` (`config/CacheConfig.java`) always uses JSON serialization
  (`GenericJackson2JsonRedisSerializer`), never Java serialization — a Java-serialized entry
  only deserializes on the exact same class on the exact same classpath and breaks silently on
  the next redeploy. TTL and key prefix come from `tradesettle.cache.*`.
- `InstrumentService.getBySymbol` is `@Cacheable`; `updatePrice` is `@CachePut`, not
  `@CacheEvict` — it already has the fresh value, so it refreshes the cache immediately instead
  of leaving a guaranteed-miss gap for the next reader. Always cache the DTO, never the entity.
- No custom `CacheErrorHandler` yet: Spring's default rethrows if Redis is unreachable, so a
  cache operation failing currently fails the request rather than degrading to "just hit the
  database." Worth adding before this goes anywhere beyond local dev.

## Scheduling & async (Day 4)
- `SettlementScheduler` (`settlement/`) runs the EOD settlement automatically via `@Scheduled`;
  cron, time zone and an enabled flag all come from `tradesettle.settlement.schedule.*`
  (default: Mon–Fri 18:30 `Asia/Kolkata`). An already-settled date is logged at INFO and
  swallowed (not an error); anything else is logged at ERROR with its stack trace — either way
  the scheduler keeps running for future dates. Disabled in every `@SpringBootTest` via
  `tradesettle.settlement.schedule.enabled=false`.
- Two deliberately separate thread pools, named differently so a thread dump shows the split:
  - `settlementExecutor` (`settle-worker-N`, `tradesettle.settlement.pool-size`) — per-client
    settlement work.
  - `notificationExecutor` (`notify-N`, `tradesettle.notifications.executor.*`) — `@Async`
    contract-note generation, triggered by `SettlementCompletedEvent`. Never shares a pool with
    settlement, so a slow or saturated notification workload can't starve settlement's own
    worker threads.
- `ContractNoteService.onSettlementCompleted` (`@Async @EventListener`) loads every client's
  obligation for the completed run and, in a loop, builds + logs + saves a contract note for
  each one; one client's failure is caught and logged, never stopping the rest.
  `GET /api/contract-notes?date=` returns only the logged-in caller's own notes.

## Endpoint access
| Endpoint | Who can call it |
|---|---|
| `POST /api/auth/register`, `POST /api/auth/login` | Anyone |
| `GET /swagger-ui.html`, `/swagger-ui/**`, `/v3/api-docs`, `/v3/api-docs/**` | Anyone |
| `GET /api/instruments`, `GET /api/instruments/{symbol}` | Any logged-in user |
| `POST /api/instruments`, `PATCH /api/instruments/{symbol}/price` | ADMIN only |
| `POST /api/trades`, `GET /api/trades`, `GET /api/trades/{id}` | Any logged-in user (own trades only) |
| `GET /api/portfolio` | Any logged-in user (own portfolio only) |
| `GET /api/contract-notes` | Any logged-in user (own notes only) |
| `POST /api/settlement/run`, `GET /api/settlement/runs/{date}`, `GET /api/settlement/obligations` | ADMIN only |
| `POST /api/dev/generate-trades` | ADMIN only, and only exists when the `dev` profile is active |
| `POST /api/charges/preview` | Anyone — not yet covered by an authorization rule |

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
- Start database + cache: `docker compose up -d postgres redis`
- Run backend: `cd backend && mvn spring-boot:run`
- Run tests: `cd backend && mvn test`
- Swagger UI: http://localhost:8080/swagger-ui.html (click **Authorize** after logging in — see
  "Security (Day 4)" above)
