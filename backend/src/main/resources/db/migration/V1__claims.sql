CREATE TABLE claim (
    id                        BIGSERIAL PRIMARY KEY,
    claim_number              VARCHAR(20)    NOT NULL UNIQUE,
    member_id                 VARCHAR(40)    NOT NULL,
    provider_npi              VARCHAR(10)    NOT NULL,
    provider_name             VARCHAR(200)   NOT NULL,
    service_date              DATE           NOT NULL,
    received_at               TIMESTAMPTZ    NOT NULL,
    procedure_code            VARCHAR(5)     NOT NULL,
    diagnosis_code            VARCHAR(8)     NOT NULL,
    billed_amount             NUMERIC(12, 2) NOT NULL CHECK (billed_amount > 0),
    in_network                BOOLEAN        NOT NULL,
    prior_auth_number         VARCHAR(40),
    provider_claims_30d       INTEGER        NOT NULL DEFAULT 0,
    member_claims_90d         INTEGER        NOT NULL DEFAULT 0,
    duplicate_suspected       BOOLEAN        NOT NULL DEFAULT FALSE,
    status                    VARCHAR(20)    NOT NULL,
    risk_score                DOUBLE PRECISION,
    risk_band                 VARCHAR(10),
    recommendation            VARCHAR(20),
    model_version             VARCHAR(40),
    source                    VARCHAR(20)    NOT NULL,
    version                   BIGINT         NOT NULL DEFAULT 0
);

CREATE INDEX idx_claim_status_risk ON claim (status, risk_score DESC);
CREATE INDEX idx_claim_provider_date ON claim (provider_npi, service_date);
CREATE INDEX idx_claim_member_date ON claim (member_id, service_date);

CREATE TABLE claim_risk_factor (
    claim_id     BIGINT           NOT NULL REFERENCES claim (id) ON DELETE CASCADE,
    position     INTEGER          NOT NULL,
    feature      VARCHAR(60)      NOT NULL,
    label        VARCHAR(120)     NOT NULL,
    raw_value    DOUBLE PRECISION NOT NULL,
    contribution DOUBLE PRECISION NOT NULL,
    PRIMARY KEY (claim_id, position)
);

CREATE TABLE claim_event (
    id          BIGSERIAL PRIMARY KEY,
    claim_id    BIGINT       NOT NULL REFERENCES claim (id) ON DELETE CASCADE,
    occurred_at TIMESTAMPTZ  NOT NULL,
    type        VARCHAR(30)  NOT NULL,
    actor       VARCHAR(60)  NOT NULL,
    from_status VARCHAR(20),
    to_status   VARCHAR(20),
    note        VARCHAR(1000)
);

CREATE INDEX idx_claim_event_claim ON claim_event (claim_id, occurred_at);
