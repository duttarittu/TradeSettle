CREATE TABLE settlement_runs (
    id              BIGSERIAL PRIMARY KEY,
    settlement_date DATE NOT NULL UNIQUE,
    status          VARCHAR(20) NOT NULL,
    mode            VARCHAR(20) NOT NULL,
    total_trades    INTEGER NOT NULL DEFAULT 0,
    settled_trades  INTEGER NOT NULL DEFAULT 0,
    failed_trades   INTEGER NOT NULL DEFAULT 0,
    started_at      TIMESTAMP NOT NULL,
    finished_at     TIMESTAMP,
    duration_ms     BIGINT
);

CREATE TABLE client_obligations (
    id                BIGSERIAL PRIMARY KEY,
    settlement_run_id BIGINT NOT NULL REFERENCES settlement_runs (id),
    user_id           BIGINT NOT NULL REFERENCES users (id),
    total_buy_value   NUMERIC(15, 2) NOT NULL,
    total_sell_value  NUMERIC(15, 2) NOT NULL,
    stt               NUMERIC(15, 2) NOT NULL,
    brokerage         NUMERIC(15, 2) NOT NULL,
    exchange_charges  NUMERIC(15, 2) NOT NULL,
    sebi_fee          NUMERIC(15, 2) NOT NULL,
    gst               NUMERIC(15, 2) NOT NULL,
    stamp_duty        NUMERIC(15, 2) NOT NULL,
    total_charges     NUMERIC(15, 2) NOT NULL,
    -- Positive = client receives (net seller); negative = client pays (net buyer).
    net_amount        NUMERIC(15, 2) NOT NULL,
    CONSTRAINT uq_client_obligations_run_user UNIQUE (settlement_run_id, user_id)
);

CREATE INDEX idx_client_obligations_run ON client_obligations (settlement_run_id);
