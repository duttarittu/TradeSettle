# Day 2 – Charges calculator + Portfolio P&L

## Day 2 goal
Statutory charges engine (STT, brokerage, exchange charges, SEBI fee, GST, stamp duty),
portfolio with P&L, and thorough unit tests. Commit after each step.

How to use: copy ONLY the text inside each grey box into Claude Code.
The ➡ lines are notes for you.

Before starting: open Docker Desktop, then run `docker compose up -d postgres`,
then `claude` in the tradesettle folder.

### Prompt 1 – Plan
```
Read CLAUDE.md. Today is Day 2: statutory charges calculator and portfolio P&L.
Give me a short plan and list the files you will create. Don't write code yet.
Only do what I ask in each message after this.
```

### Prompt 2 – Charge configuration
```
Create a ChargesProperties class bound with @ConfigurationProperties to
tradesettle.charges.* in application.yml. Include: STT delivery rate, STT intraday
sell rate, brokerage percentage, brokerage max per order, exchange transaction
charge rate, SEBI fee rate, GST rate (18%), stamp duty delivery buy rate, stamp duty
intraday buy rate. Use simplified illustrative values and BigDecimal. Explain
@ConfigurationProperties vs @Value.
```
➡ Commit: `feat: configurable charge rates`

### Prompt 3 – Charge calculators (Strategy pattern)
```
Create a ChargeCalculator interface and one implementation per charge in the
charges package: SttCalculator, BrokerageCalculator, ExchangeChargeCalculator,
SebiFeeCalculator, StampDutyCalculator and GstCalculator (GST applies on brokerage +
exchange charges + SEBI fee). Create a ChargesService that runs them for a trade and
returns a ChargeBreakdown record. Follow the business rules in CLAUDE.md exactly:
STT intraday on sell only, stamp duty on buy only, brokerage = lower of percentage or
max per order. Round final amounts HALF_UP to 2 decimals. Explain why the Strategy
pattern fits here.
```
➡ Commit: `feat: statutory charge calculators using strategy pattern`

### Prompt 4 – Tests for charges (very important)
```
Write thorough JUnit 5 unit tests for every calculator and ChargesService:
delivery buy, delivery sell, intraday buy, intraday sell, brokerage cap applied vs
not applied, GST on the correct base, rounding cases, and a zero/invalid input case.
Use parameterized tests where it helps. Run mvn test and fix any failures.
```
➡ Run tests in IntelliJ: right-click src/test/java → Run 'All Tests'. All green?
➡ Commit: `test: unit tests for charge calculators`

### Prompt 5 – Charges preview API
```
Add an endpoint POST /api/charges/preview that takes symbol, side, tradeType,
quantity and price, and returns the full ChargeBreakdown plus total cost (buy) or
net proceeds (sell). Add validation, Swagger docs and a @WebMvcTest.
```
➡ Test in Swagger: buy 100 INFY delivery at 1500. Check every charge shows and the total makes sense.
➡ Commit: `feat: charges preview API`

### Prompt 6 – Portfolio & P&L
```
Create a PortfolioService and endpoint GET /api/portfolio (userId from header for
now). For each holding return: symbol, quantity, average buy price, current price
(instrument last price), invested value, current value, unrealised P&L and P&L %.
Also return portfolio totals. Use Java Streams and BigDecimal. Write unit tests with
Mockito covering profit, loss and empty portfolio.
```
➡ Test in Swagger: place 2–3 BUY trades, update one stock's price, then call GET /api/portfolio.
➡ Commit: `feat: portfolio with unrealised P&L`

### Prompt 7 – Interview review
```
Act as a Java interviewer. Ask me 10 questions one at a time about today's code:
BigDecimal vs double, rounding, Strategy pattern, SOLID (open/closed), Streams,
@ConfigurationProperties, parameterized tests, Mockito. Wait for my answer each
time, then correct me.
```

### End of day
```
git push
```
Add 3 lines to NOTES.md: what you built, what you learned, what confused you.
