-- V1: initial schema for api-monitor-dashboard.
--
-- This must stay in lockstep with RequestMetricEntity and AlertEntity --
-- spring.jpa.hibernate.ddl-auto=validate means Hibernate will refuse to
-- start the application if this schema and the entity annotations drift
-- apart, which is the entire point of using "validate" rather than
-- "update": drift becomes a loud startup failure, not a silent runtime bug.

CREATE TABLE request_metrics (
    id              BIGSERIAL PRIMARY KEY,
    endpoint        VARCHAR(512)    NOT NULL,
    http_method     VARCHAR(16)     NOT NULL,
    status_code     INTEGER         NOT NULL,
    duration_millis BIGINT          NOT NULL,
    timestamp       TIMESTAMPTZ     NOT NULL
);

CREATE INDEX idx_request_metrics_timestamp ON request_metrics (timestamp);
CREATE INDEX idx_request_metrics_endpoint_method ON request_metrics (endpoint, http_method);

CREATE TABLE alerts (
    id              BIGSERIAL PRIMARY KEY,
    endpoint        VARCHAR(512)    NOT NULL,
    http_method     VARCHAR(16)     NOT NULL,
    alert_type      VARCHAR(32)     NOT NULL,
    severity        VARCHAR(16)     NOT NULL,
    message         VARCHAR(1024)   NOT NULL,
    observed_value  DOUBLE PRECISION NOT NULL,
    threshold_value DOUBLE PRECISION NOT NULL,
    triggered_at    TIMESTAMPTZ     NOT NULL
);

CREATE INDEX idx_alerts_triggered_at ON alerts (triggered_at);
