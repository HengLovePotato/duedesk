-- Tickets carry a snapshot of their SLA targets plus concrete due and warning
-- instants, so queue filters ("overdue", "at risk") are plain indexed comparisons.
CREATE TABLE tickets (
    id                          BIGINT GENERATED ALWAYS AS IDENTITY (START WITH 1001) PRIMARY KEY,
    subject                     VARCHAR(200) NOT NULL,
    description                 TEXT         NOT NULL,
    status                      VARCHAR(10)  NOT NULL DEFAULT 'NEW',
    priority                    VARCHAR(8)   NOT NULL,
    requester_id                BIGINT       NOT NULL REFERENCES users (id),
    assignee_id                 BIGINT       REFERENCES users (id),
    created_at                  TIMESTAMPTZ  NOT NULL,
    updated_at                  TIMESTAMPTZ  NOT NULL,
    first_responded_at          TIMESTAMPTZ,
    resolved_at                 TIMESTAMPTZ,
    closed_at                   TIMESTAMPTZ,
    reopened_count              INTEGER      NOT NULL DEFAULT 0,
    sla_first_response_minutes  INTEGER      NOT NULL,
    sla_resolution_minutes      INTEGER      NOT NULL,
    sla_business_hours          BOOLEAN      NOT NULL,
    first_response_due_at       TIMESTAMPTZ  NOT NULL,
    first_response_warn_at      TIMESTAMPTZ  NOT NULL,
    resolution_due_at           TIMESTAMPTZ  NOT NULL,
    resolution_warn_at          TIMESTAMPTZ  NOT NULL,
    sla_paused_since            TIMESTAMPTZ,
    sla_paused_minutes          BIGINT       NOT NULL DEFAULT 0,
    version                     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT tickets_status_check CHECK (status IN ('NEW', 'OPEN', 'PENDING', 'RESOLVED', 'CLOSED')),
    CONSTRAINT tickets_priority_check CHECK (priority IN ('URGENT', 'HIGH', 'NORMAL', 'LOW')),
    CONSTRAINT tickets_subject_not_blank CHECK (length(btrim(subject)) > 0),
    CONSTRAINT tickets_description_length CHECK (char_length(description) BETWEEN 1 AND 10000),
    -- The resolution clock runs only while a ticket is NEW or OPEN.
    CONSTRAINT tickets_clock_matches_status CHECK ((status IN ('NEW', 'OPEN')) = (sla_paused_since IS NULL)),
    CONSTRAINT tickets_resolved_at_matches_status CHECK ((status IN ('RESOLVED', 'CLOSED')) = (resolved_at IS NOT NULL)),
    CONSTRAINT tickets_closed_at_matches_status CHECK ((status = 'CLOSED') = (closed_at IS NOT NULL)),
    CONSTRAINT tickets_paused_minutes_non_negative CHECK (sla_paused_minutes >= 0),
    CONSTRAINT tickets_reopened_non_negative CHECK (reopened_count >= 0),
    CONSTRAINT tickets_warn_before_due CHECK (
        first_response_warn_at <= first_response_due_at AND resolution_warn_at <= resolution_due_at
    )
);

CREATE INDEX tickets_status_idx ON tickets (status);
CREATE INDEX tickets_assignee_status_idx ON tickets (assignee_id, status);
CREATE INDEX tickets_requester_created_idx ON tickets (requester_id, created_at DESC);
-- Partial index for the "what breaches next" queue: only tickets whose clock is running.
CREATE INDEX tickets_running_resolution_due_idx ON tickets (resolution_due_at) WHERE status IN ('NEW', 'OPEN');
CREATE INDEX tickets_resolved_at_idx ON tickets (resolved_at) WHERE resolved_at IS NOT NULL;

-- Conversation: public replies are visible to the requester, internal notes are not.
CREATE TABLE ticket_comments (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ticket_id  BIGINT      NOT NULL REFERENCES tickets (id) ON DELETE CASCADE,
    author_id  BIGINT      NOT NULL REFERENCES users (id),
    body       TEXT        NOT NULL,
    internal   BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ticket_comments_body_length CHECK (char_length(btrim(body)) BETWEEN 1 AND 10000)
);

CREATE INDEX ticket_comments_ticket_created_idx ON ticket_comments (ticket_id, created_at);

-- Append-only audit trail of everything that happened to a ticket.
CREATE TABLE ticket_events (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ticket_id  BIGINT      NOT NULL REFERENCES tickets (id) ON DELETE CASCADE,
    actor_id   BIGINT      REFERENCES users (id),
    type       VARCHAR(20) NOT NULL,
    from_value VARCHAR(100),
    to_value   VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ticket_events_type_check CHECK (
        type IN ('CREATED', 'STATUS_CHANGED', 'ASSIGNED', 'PRIORITY_CHANGED', 'REPLIED', 'NOTE_ADDED')
    )
);

CREATE INDEX ticket_events_ticket_created_idx ON ticket_events (ticket_id, created_at);
