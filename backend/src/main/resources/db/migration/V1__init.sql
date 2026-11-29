CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    name          VARCHAR(255) NOT NULL,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(20) NOT NULL
);

CREATE TABLE instruments (
    id         BIGSERIAL PRIMARY KEY,
    symbol     VARCHAR(20) NOT NULL UNIQUE,
    name       VARCHAR(255) NOT NULL,
    isin       VARCHAR(12) NOT NULL UNIQUE,
    last_price NUMERIC(15, 2) NOT NULL
);

CREATE TABLE trades (
    id            BIGSERIAL PRIMARY KEY,
    user_id       BIGINT NOT NULL REFERENCES users (id),
    instrument_id BIGINT NOT NULL REFERENCES instruments (id),
    side          VARCHAR(10) NOT NULL,
    quantity      INTEGER NOT NULL,
    price         NUMERIC(15, 2) NOT NULL,
    trade_type    VARCHAR(20) NOT NULL,
    trade_date    DATE NOT NULL,
    status        VARCHAR(20) NOT NULL DEFAULT 'PENDING'
);

-- The settlement engine's main read path is "all PENDING trades for a date".
CREATE INDEX idx_trades_status_date ON trades (status, trade_date);
CREATE INDEX idx_trades_user ON trades (user_id);

CREATE TABLE holdings (
    id                 BIGSERIAL PRIMARY KEY,
    user_id            BIGINT NOT NULL REFERENCES users (id),
    instrument_id      BIGINT NOT NULL REFERENCES instruments (id),
    quantity           INTEGER NOT NULL,
    average_buy_price  NUMERIC(15, 2) NOT NULL,
    CONSTRAINT uq_holdings_user_instrument UNIQUE (user_id, instrument_id)
);
