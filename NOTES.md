# Day 2 Notes

- **Built:** configurable statutory charge rates, a Strategy-pattern charge engine (STT, brokerage, exchange charges, SEBI fee, stamp duty, GST), a `/api/charges/preview` endpoint, and a portfolio endpoint with unrealised P&L.
- **Learned:** how to let one strategy (GST) depend on others' results without breaking the Strategy pattern's uniform interface — an ordered `List<ChargeCalculator>` plus an immutable context that accumulates each result as it goes.
- **Confused by:** `@Transactional(readOnly = true)` being required just to read a holding's lazily-fetched `Instrument` after the repository call returns, since `open-in-view` is disabled.
