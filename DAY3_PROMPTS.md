# Day 3 – Multithreaded EOD Settlement Engine

## Day 3 goal
An end-of-day settlement batch: pick up all PENDING trades for a date, group them by
client, settle each client on its own thread, calculate each client's net obligation
(what they pay or receive, after charges), and make sure a date can be settled only once.
This is the day interviewers will ask most about: threads, ExecutorService,
CompletableFuture, transactions and idempotency.

How to use: copy ONLY the text inside each grey box into Claude Code.
The ➡ lines are notes for you.

Before starting: open Docker Desktop, then run `docker compose up -d postgres`,
then `claude` in the TradeSettle folder.

### Prompt 1 – Plan
```
Read CLAUDE.md and NOTES.md. Today is Day 3: the multithreaded EOD settlement engine,
as described in the "Settlement engine" section of CLAUDE.md. Give me a short plan
and list the files you will create or change. Don't write code yet.
Only do what I ask in each message after this.
```

### Prompt 2 – Tables, entities and repositories
```
Add a Flyway migration V3__settlement.sql with two tables:
1. settlement_runs: id, settlement_date (UNIQUE), status (RUNNING/COMPLETED/FAILED),
   mode (PARALLEL/SEQUENTIAL), total_trades, settled_trades, failed_trades,
   started_at, finished_at, duration_ms.
2. client_obligations: id, settlement_run_id, user_id, total_buy_value,
   total_sell_value, stt, brokerage, exchange_charges, sebi_fee, gst, stamp_duty,
   total_charges, net_amount (positive = client receives, negative = client pays).
   Unique on (settlement_run_id, user_id).
Create the SettlementRun and ClientObligation entities (follow the Domain model in
CLAUDE.md), enums SettlementStatus and SettlementMode, and repositories.
Add a TradeRepository method that loads all PENDING trades for a date with their
user and instrument fetched in the same query (JOIN FETCH), and explain why lazy
loading would break once these trades are passed to other threads.
```
➡ Run the app once in IntelliJ. If it starts, Flyway ran V3 and Hibernate validated the new tables.
➡ Commit: `feat: settlement run and client obligation tables`

### Prompt 3 – Settle one client (the unit of work)
```
In the settlement package create a ClientSettlementProcessor bean with a method that
settles ONE client's trades in its own transaction: for each trade calculate charges
with ChargesService, add up buy value, sell value and every charge, compute
net_amount = sell value - buy value - total charges, save one ClientObligation and
mark the trades SETTLED. If anything fails, the whole client rolls back, and in a
separate transaction that client's trades are marked FAILED with a log message.
Use BigDecimal and HALF_UP to 2 decimals. Explain: why this must be a separate bean
(Spring proxy / self-invocation), why each thread needs its own transaction, and
what REQUIRES_NEW does.
```
➡ Commit: `feat: per-client settlement processor`

### Prompt 4 – The parallel engine
```
Create SettlementService.runSettlement(LocalDate date, SettlementMode mode):
1. Idempotency: insert a settlement_runs row with status RUNNING first. If the date
   already has a run, reject it with a SettlementAlreadyRunException (409 in
   GlobalExceptionHandler). Rely on the UNIQUE constraint so two calls at the same
   moment can't both start.
2. Load PENDING trades for the date, group by user with Collectors.groupingBy.
3. PARALLEL: submit each client's group to a fixed-size ExecutorService using
   CompletableFuture.supplyAsync, handle each future's failure on its own so one
   client failing doesn't stop the others, then wait with allOf().join().
   SEQUENTIAL: same work in a simple loop.
4. Update the run with counts, finished_at, duration_ms and COMPLETED, and log a
   summary line with the mode and time taken.
Define the ExecutorService as a bean in config, pool size from
tradesettle.settlement.pool-size in application.yml, threads named
"settle-worker-N", and shut it down cleanly when the app stops.
Explain the thread-safety choices in comments.
```
➡ Commit: `feat: multithreaded EOD settlement engine`

### Prompt 5 – Settlement APIs
```
Add a SettlementController:
- POST /api/settlement/run?date=YYYY-MM-DD&mode=PARALLEL (mode optional, default PARALLEL)
  returns the run summary.
- GET /api/settlement/runs/{date} returns that run.
- GET /api/settlement/obligations?date=YYYY-MM-DD returns each client's obligation.
Use record DTOs, validation, Swagger docs, and a @WebMvcTest including the 409 case.
```
➡ Test in Swagger: place 3–4 trades for 2 users today (Day 1 Trade API), then run
settlement for today's date. Check the trades are now SETTLED and the obligations
make sense: a BUY client should have a negative net amount, a SELL client a positive one.
➡ Run the same date again. You should get a 409.
➡ Commit: `feat: settlement REST APIs`

### Prompt 6 – Tests (very important)
```
Write tests for the settlement engine:
1. Mockito unit tests for SettlementService: trades grouped correctly by client, one
   client throwing an exception still lets the others settle, re-running a date is
   rejected, sequential and parallel give the same result.
2. Unit tests for ClientSettlementProcessor: net amount for buy-only, sell-only and
   mixed clients, with charges.
3. A Testcontainers integration test: create users and PENDING trades, run PARALLEL
   settlement, assert every trade is SETTLED and obligations are saved. Then call
   runSettlement for the same date from two threads at once and assert only one
   succeeds.
Run mvn test and fix any failures.
```
➡ Run tests in IntelliJ: right-click src/test/java → Run 'All Tests'. All green?
➡ Commit: `test: settlement engine unit and integration tests`

### Prompt 7 – Parallel vs sequential (a good interview story)
```
Add a dev-profile-only endpoint POST /api/dev/generate-trades?users=50&tradesPerUser=200&date=
that creates test users and PENDING trades for that date in batches. Then explain
how I can compare PARALLEL vs SEQUENTIAL time from the logs, why the speed-up is
less than the pool size (database connections, Hikari pool size, locks), and what
pool size you would pick and why.
```
➡ Generate data for two different dates. Settle one date SEQUENTIAL and the other PARALLEL.
Write down both times in NOTES.md. "Settlement went from X ms to Y ms with 8 threads" is a
great line for your resume and interviews.
➡ Commit: `feat: dev test-data generator for settlement benchmarking`

### Prompt 8 – Interview review
```
Act as a Java interviewer. Ask me 10 questions one at a time about today's code:
ExecutorService vs creating threads, fixed pool sizing, CompletableFuture
(supplyAsync, exceptionally/handle, allOf), shutdown vs shutdownNow, transactions
across threads, @Transactional self-invocation, REQUIRES_NEW, LazyInitializationException,
idempotency with a unique constraint, and race conditions. Wait for my answer each
time, then correct me.
```

### End of day
```
git push
```
Add 3 lines to NOTES.md: what you built, what you learned, what confused you.

---

## Tips
- This is the heaviest day. If you run out of time, finish Prompts 1–6 and push.
  Prompt 7 can move to the start of Day 4.
- Threads are easy to get wrong silently. If a test passes "sometimes", tell Claude
  Code: "This test is flaky. Find the race condition and explain it to me."
- Your NSE batch experience is your strength here. In interviews, connect it:
  "In Pro*C our EOD batch did X; in Java I did the same with an ExecutorService."
