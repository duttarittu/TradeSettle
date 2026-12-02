# Day 4 – Spring Security JWT, Redis Cache, Scheduler, Async

## Day 4 goal
Turn TradeSettle into a "real" secured backend:
1. **Security:** users register and log in, get a JWT, and every API knows who is calling.
   The temporary `X-User-Id` header goes away. Settlement and price updates are ADMIN only.
2. **Redis cache:** instrument lookups come from Redis instead of hitting PostgreSQL every time.
3. **Scheduler:** EOD settlement runs by itself every weekday evening.
4. **Async:** after settlement, contract notes are "sent" to each client in the background,
   without slowing the settlement down.

Interviewers love these topics: the security filter chain, JWT vs sessions, BCrypt,
cache eviction, @Scheduled vs a real job scheduler, and @Async proxies.

How to use: copy ONLY the text inside each grey box into Claude Code.
The ➡ lines are notes for you.

Before starting: open Docker Desktop, then run `docker compose up -d postgres`,
then `claude` in the TradeSettle folder.

---

## Step 0 – Close out Day 3 (10 minutes)
➡ Your last commit isn't pushed yet. Run: `git push`
➡ Add 3 Day 3 lines to NOTES.md (built / learned / confused), then commit `docs: Day 3 notes`.
➡ Day 3 Prompt 7 (the parallel vs sequential benchmark) wasn't done. It gives you a great
resume line, so do it now if you have 30 minutes. Otherwise skip it and do it on Day 7.
```
Do Day 3 Prompt 7 from DAY3_PROMPTS.md: a dev-profile-only endpoint
POST /api/dev/generate-trades?users=50&tradesPerUser=200&date= that creates test users
and PENDING trades in batches. Then tell me how to compare PARALLEL vs SEQUENTIAL from the logs.
```
➡ Commit: `feat: dev test-data generator for settlement benchmarking`

---

### Prompt 1 – Plan
```
Read CLAUDE.md and NOTES.md. Today is Day 4: Spring Security with JWT, Redis caching,
a scheduled EOD settlement job, and async processing. We are on Spring Boot 4.2 /
Spring Framework 7 / Spring Security 7, so check that every dependency and API you
use is compatible with that (no deprecated WebSecurityConfigurerAdapter style).
Give me a short plan for the whole day and list the files you will create or change.
Don't write code yet. Only do what I ask in each message after this.
```

### Prompt 2 – Register and login (BCrypt + JWT)
```
Add Spring Security and a JWT library (tell me which one, which version, and why).
Build:
1. A JwtService that creates and validates tokens. Subject = user id, claims = email
   and role, expiry configurable. The secret and expiry go in application.yml under
   tradesettle.security.jwt.* bound with @ConfigurationProperties. The secret must come
   from an environment variable with a dev-only default, never hardcoded in Java.
2. A PasswordEncoder bean using BCrypt.
3. An AuthController:
   - POST /api/auth/register (name, email, password) creates a CLIENT user with a
     BCrypt password hash. Duplicate email = 409.
   - POST /api/auth/login (email, password) returns { token, expiresAt, role }.
     Wrong email or password = 401 with the same message for both.
   Use record DTOs and validation (valid email, password at least 8 characters).
4. Add a findByEmail method to UserRepository.
5. In the dev profile only, create an ADMIN user at startup if it doesn't exist
   (email and password from application.yml), so I can test admin APIs.
Don't secure the other endpoints yet. Explain: why BCrypt and not SHA-256, what is
inside a JWT (header, payload, signature), and why the same message for wrong
email and wrong password.
```
➡ Run the app. In Swagger, register yourself, then log in. Copy the token and paste it into
https://jwt.io to see what's inside. Notice the payload is readable: never put secrets in it.
➡ Commit: `feat: user registration and login with BCrypt and JWT`

### Prompt 3 – Secure the APIs
```
Now secure the application:
1. A JwtAuthenticationFilter (OncePerRequestFilter) that reads the
   "Authorization: Bearer <token>" header, validates it, and puts the user into the
   SecurityContext. Invalid or expired token = 401.
2. A SecurityFilterChain bean: stateless sessions, CSRF disabled (explain why that is
   safe for a stateless JWT API), and these rules:
   - Public: /api/auth/**, Swagger UI and /v3/api-docs/**
   - GET /api/instruments/** : any logged-in user
   - POST/PATCH /api/instruments/** : ADMIN only
   - /api/settlement/** : ADMIN only
   - /api/trades/** and /api/portfolio/** : any logged-in user
   - /api/dev/** : dev profile only, ADMIN
3. 401 and 403 must return the same error JSON as GlobalExceptionHandler
   (custom AuthenticationEntryPoint and AccessDeniedHandler).
4. Remove the X-User-Id header from TradeController and PortfolioController. Get the
   user id from the logged-in user instead (@AuthenticationPrincipal or a small helper).
   A client must only ever see their own trades and portfolio.
5. Add the Bearer auth scheme to the OpenAPI config so Swagger shows an "Authorize" button.
Draw me a simple text diagram of what happens to one request, from the filter chain to
the controller.
```
➡ Restart. In Swagger, call GET /api/trades without logging in: you should get 401.
➡ Log in, click **Authorize**, paste the token, and call it again: now it works.
➡ Log in as your CLIENT user and call POST /api/settlement/run: you should get 403.
Log in as ADMIN and run it: it works.
➡ Commit: `feat: JWT authentication and role-based authorization`

### Prompt 4 – Fix and add security tests
```
Run mvn test. The @WebMvcTest controller tests will probably fail now because of
security. Fix them properly (don't disable security in tests): use spring-security-test
with a mock JWT user or @WithMockUser, and add tests for:
- JwtService: valid token, expired token, tampered token, wrong secret
- AuthController / service: register success, duplicate email 409, login success,
  wrong password 401
- Each secured endpoint group: no token = 401, CLIENT on an ADMIN endpoint = 403
- A client cannot read another client's trade by id
Update the CLAUDE.md "Commands" and domain notes if anything changed. Run mvn test
until everything is green.
```
➡ Run all tests in IntelliJ: right-click src/test/java → Run 'All Tests'.
➡ Commit: `test: security, JWT and auth tests`

### Prompt 5 – Redis cache
```
Add Redis caching:
1. Add a redis service (redis:7) to docker-compose.yml on port 6379.
2. Add spring-boot-starter-data-redis and caching. Configure a RedisCacheManager with
   JSON serialization (not Java serialization), a key prefix, and a TTL from
   application.yml (e.g. 10 minutes).
3. In InstrumentService: @Cacheable on getBySymbol, and keep the cache correct when
   data changes: updatePrice must update or evict that symbol's entry (@CachePut or
   @CacheEvict, explain which you chose and why). Cache the DTO, not the JPA entity.
4. Log a DEBUG line inside getBySymbol so I can see when the database is really hit.
5. In tests, don't require Redis for normal unit and @WebMvcTest tests. Add one
   Testcontainers Redis integration test that proves: first call hits the database,
   second call doesn't, and after a price update the new price is returned.
Explain: cache-aside, TTL, cache invalidation, why caching the portfolio is harder
than caching an instrument, and what happens if Redis is down.
```
➡ Run `docker compose up -d redis`, then restart the app.
➡ Call GET /api/instruments/INFY twice. The SQL log should appear only the first time.
➡ See the key in Redis: `docker exec -it tradesettle-redis redis-cli KEYS '*'`
➡ PATCH the price, then GET again: the new price should come back.
➡ Commit: `feat: Redis caching for instruments`

### Prompt 6 – Scheduled EOD settlement
```
Add a scheduled job that runs EOD settlement automatically:
1. @EnableScheduling in a config class. A SettlementScheduler component in the
   settlement package with a @Scheduled cron that runs Monday to Friday at 18:30,
   time zone Asia/Kolkata. Cron, zone and an enabled flag come from application.yml
   (tradesettle.settlement.schedule.*). Disabled in tests.
2. It settles today's date in PARALLEL mode. If the date was already settled (for
   example an admin ran it manually), log it at INFO and don't treat it as an error.
   Any other exception is logged with the stack trace; the scheduler must keep running.
3. Make sure the scheduler thread is not the same pool as settle-worker threads.
4. Unit test it with Mockito (normal run, already-run case, unexpected exception).
Explain: what a cron expression means field by field, fixedRate vs fixedDelay vs cron,
and what would go wrong if we ran 3 instances of this app (and how ShedLock or
Quartz with a database would fix it). Don't add ShedLock, just explain.
```
➡ To see it work, temporarily set the cron to run in 2 minutes from now, place a trade,
watch the log, then set it back.
➡ Commit: `feat: scheduled EOD settlement job`

### Prompt 7 – Async contract notes after settlement
```
After a settlement run finishes, each client should get a "contract note" (a summary
of their trades, charges and net amount). Building and sending it must not slow down
settlement. Do this:
1. @EnableAsync and a separate ThreadPoolTaskExecutor bean for notifications
   (core/max/queue sizes from application.yml, thread names "notify-N", and a clear
   rejection policy). Explain why it is a different pool from settle-worker.
2. When a run COMPLETES, publish a SettlementCompletedEvent (run id and date) with
   ApplicationEventPublisher.
3. A ContractNoteService with an @Async @EventListener method that loads each client's
   obligation and "sends" the contract note. For now "send" = log it and save a row
   in a new contract_notes table (Flyway V4: id, settlement_run_id, user_id, content,
   created_at). One client failing must not stop the others.
4. GET /api/contract-notes?date=YYYY-MM-DD for the logged-in client (own notes only).
5. Tests: the listener handles a failing client, the API returns only my notes, and an
   integration test that waits for the async work to finish (Awaitility, tell me if
   you add it).
Explain: how @Async works through a proxy, why calling an @Async method from the
same class does nothing async, what happens to exceptions in @Async void methods,
and @EventListener vs @TransactionalEventListener.
```
➡ Run settlement as ADMIN. The API should return immediately; a moment later the log shows
"notify-1 ... contract note sent" lines. Then log in as a client and GET your contract notes.
➡ Commit: `feat: async contract notes after settlement`

### Prompt 8 – Final check
```
Run mvn test and fix anything red. Then go through all of today's work and check:
no secrets in code, no field injection, every new config value is in application.yml,
CLAUDE.md is updated (security rules, Redis, scheduler, async pools, how to log in
from Swagger). Give me a list of every endpoint with who can call it.
```
➡ Commit: `docs: Day 4 updates to CLAUDE.md`

### Prompt 9 – Interview review
```
Act as a Java interviewer. Ask me 10 questions one at a time about today's code:
the Spring Security filter chain, JWT vs session, where you'd store the token on the
frontend, token expiry and refresh tokens, BCrypt, 401 vs 403, CSRF and stateless APIs,
@Cacheable/@CachePut/@CacheEvict and stale data, @Scheduled in a multi-instance
deployment, and @Async proxies and thread pools. Wait for my answer each time,
then correct me.
```

### End of day
```
git push
```
Add 3 lines to NOTES.md: what you built, what you learned, what confused you.

---

## Tips
- This is a big day too. Priority order: Prompts 2–4 (security) are a must, because the
  React app on Day 5 needs login. If you run short of time, Prompt 7 (async) can move to Day 6.
- Security bugs fail loudly (401/403 everywhere). If something is blocked that shouldn't be,
  tell Claude Code: "Turn on DEBUG logging for org.springframework.security and explain
  which filter rejected my request."
- Old test users from Day 2/3 have password_hash 'x', so they can't log in. Register new
  users through /api/auth/register.
- Interview link to your NSE work: "Our EOD batch was triggered by a scheduler/cron on Linux;
  in Spring I used @Scheduled, and I know that for multiple servers you need a lock like
  ShedLock so the batch runs once."
