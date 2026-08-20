CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS orders (
    id VARCHAR(40) PRIMARY KEY,
    owner_id VARCHAR(80) NOT NULL,
    item VARCHAR(200) NOT NULL,
    status VARCHAR(40) NOT NULL,
    eta DATE
);

CREATE INDEX IF NOT EXISTS idx_orders_owner ON orders(owner_id, id);

CREATE TABLE IF NOT EXISTS tickets (
    ticket_no VARCHAR(40) PRIMARY KEY,
    order_id VARCHAR(40) NOT NULL REFERENCES orders(id),
    owner_id VARCHAR(80) NOT NULL,
    type VARCHAR(20) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL,
    requested_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_tickets_pending ON tickets(status, requested_at);
CREATE UNIQUE INDEX IF NOT EXISTS uq_tickets_pending_order
    ON tickets(order_id, owner_id, type) WHERE status = 'PENDING';

CREATE TABLE IF NOT EXISTS audit_events (
    id BIGSERIAL PRIMARY KEY,
    trace_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(40) NOT NULL,
    tool_name VARCHAR(80),
    user_id VARCHAR(80) NOT NULL,
    arguments VARCHAR(1000),
    result VARCHAR(200) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_trace ON audit_events(trace_id, created_at);

