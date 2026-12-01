CREATE TABLE decision (
    id UUID PRIMARY KEY,
    agent_run_id UUID NOT NULL UNIQUE REFERENCES agent_run(id),
    message_id UUID NOT NULL REFERENCES dlq_message(id),
    action VARCHAR(16) NOT NULL,
    status VARCHAR(32) NOT NULL,
    estimated_cost NUMERIC(18, 8) NOT NULL,
    reason TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_decision_action CHECK (action IN ('REPROCESS', 'ESCALATE')),
    CONSTRAINT chk_decision_status CHECK (
        status IN ('ESCALATED', 'AWAITING_APPROVAL', 'REPROCESSING', 'EXECUTING', 'REPROCESSED', 'FAILED')
    ),
    CONSTRAINT chk_decision_cost CHECK (estimated_cost >= 0)
);

CREATE INDEX idx_decision_message_id ON decision(message_id);
CREATE INDEX idx_decision_status ON decision(status);

CREATE TABLE approval (
    id UUID PRIMARY KEY,
    decision_id UUID NOT NULL UNIQUE REFERENCES decision(id),
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    reviewed_at TIMESTAMPTZ,
    CONSTRAINT chk_approval_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
);

CREATE INDEX idx_approval_status_created_at ON approval(status, created_at);
