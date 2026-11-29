# Day 1 – Claude Code prompt sequence

## Before you start (one-time setup)
Install and check versions:
- Java 21 → `java -version`
- Maven → `mvn -v`
- Docker Desktop → `docker -v`
- Git → `git --version`
- Node.js 20+ (needed on Day 5) → `node -v`
- Claude Code → `claude --version`

Then:
```
mkdir tradesettle && cd tradesettle
git init
# copy CLAUDE.md into this folder
claude
```

Create an empty GitHub repo named `tradesettle` and connect it:
`git remote add origin https://github.com/<your-username>/tradesettle.git`

---

## Day 1 goal
Project skeleton + PostgreSQL in Docker + entities + Trade/Instrument CRUD APIs + Swagger,
with tests. Commit after each step.

### Prompt 1 – Understand the plan
```
Read CLAUDE.md. Summarise the project in 5 lines, then give me a plan for Day 1:
project skeleton, docker-compose with PostgreSQL, Flyway migrations, entities,
repositories, and CRUD APIs for Instrument and Trade with Swagger. List the files
you will create. Don't write code yet.
```

### Prompt 2 – Skeleton + database
```
Create the backend Maven project (Spring Boot 3, Java 21) in /backend with these
dependencies: web, data-jpa, validation, postgresql, flyway, springdoc-openapi,
lombok, spring-boot-starter-test, testcontainers. Create docker-compose.yml with a
PostgreSQL 16 service and a .gitignore. Configure application.yml with dev profile.
Then tell me the commands to start Postgres and run the app.
```
➡ Run it yourself: `docker compose up -d postgres` and `mvn spring-boot:run`. Check that it starts.
➡ Commit: `chore: initial Spring Boot project with PostgreSQL docker-compose`

### Prompt 3 – Entities + migrations
```
Create the JPA entities User, Instrument, Trade and Holding as described in
CLAUDE.md, with enums for Role, Side, TradeType and TradeStatus. Write the Flyway
migration V1__init.sql and V2__seed_instruments.sql (seed 10 NSE stocks like INFY,
TCS, RELIANCE, HDFCBANK with sample prices). Explain why you chose each
relationship mapping and fetch type.
```
➡ Commit: `feat: add domain entities and Flyway migrations`

### Prompt 4 – Instrument APIs
```
Build Instrument APIs: list with pagination, get by symbol, create (admin later),
update price. Use record DTOs, a mapper, a service interface + impl, and a global
@RestControllerAdvice with a consistent error response. Add Swagger annotations.
Write unit tests for the service with Mockito and a @WebMvcTest for the controller.
Run mvn test.
```
➡ Open http://localhost:8080/swagger-ui.html and try the APIs yourself.
➡ Commit: `feat: instrument REST APIs with validation and error handling`

### Prompt 5 – Trade APIs
```
Build Trade APIs: place trade (BUY/SELL, DELIVERY/INTRADAY), list my trades with
filters (date, symbol, status) and pagination, get trade by id. On BUY update the
Holding (quantity and weighted average price); on SELL validate that the quantity
held is enough and reduce it. Use @Transactional correctly and explain why.
Use BigDecimal everywhere. For now pass userId as a request header; security comes
on Day 4. Write unit tests including: sell more than held → error, average price
calculation, rounding.
```
➡ Commit: `feat: trade placement with holdings update`

### Prompt 6 – Repository test with Testcontainers
```
Add a @DataJpaTest for TradeRepository using Testcontainers PostgreSQL, testing the
custom filter query. Explain the difference between @DataJpaTest, @WebMvcTest and
@SpringBootTest.
```
➡ Commit: `test: repository tests with Testcontainers`

### Prompt 7 – Interview review (most important)
```
Act as a Java interviewer. Based on today's code, ask me 10 questions one at a time
(Spring Boot, JPA, @Transactional, BigDecimal, exception handling, testing). Wait
for my answer to each, then correct me.
```

### End of day
```
git push -u origin main
```
Write 3 lines in a NOTES.md: what you built, what you learned, what confused you.

---

## Tips
- If Claude Code goes off-plan, say: "Stop. Only do <X>. Follow CLAUDE.md."
- If you don't understand something, ask: "Explain this like I'm in an interview."
- Read every file before you commit. You must be able to explain it.
- Don't let Day 1 run long: if CRUD works and tests pass, stop and push.
