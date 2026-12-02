CREATE TABLE contract_notes (
    id                BIGSERIAL PRIMARY KEY,
    settlement_run_id BIGINT NOT NULL REFERENCES settlement_runs (id),
    user_id           BIGINT NOT NULL REFERENCES users (id),
    content           TEXT NOT NULL,
    created_at        TIMESTAMP NOT NULL
);

-- The main read path is "this client's notes for a given settlement date",
-- which joins through settlement_run_id to settlement_runs.settlement_date.
CREATE INDEX idx_contract_notes_user_run ON contract_notes (user_id, settlement_run_id);
