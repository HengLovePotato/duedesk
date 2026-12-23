-- Single-row workspace settings: the helpdesk's name, time zone and SLA knobs.
CREATE TABLE workspace_settings (
    id               SMALLINT PRIMARY KEY DEFAULT 1,
    name             VARCHAR(100) NOT NULL,
    time_zone        VARCHAR(64)  NOT NULL,
    at_risk_percent  INTEGER      NOT NULL DEFAULT 25,
    auto_close_days  INTEGER      NOT NULL DEFAULT 7,
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT workspace_settings_singleton CHECK (id = 1),
    CONSTRAINT workspace_settings_at_risk_range CHECK (at_risk_percent BETWEEN 5 AND 90),
    CONSTRAINT workspace_settings_auto_close_range CHECK (auto_close_days BETWEEN 1 AND 90)
);

-- Weekly opening hours, one row per ISO weekday (1 = Monday ... 7 = Sunday).
CREATE TABLE business_hours (
    weekday    SMALLINT PRIMARY KEY,
    is_open    BOOLEAN NOT NULL,
    open_time  TIME,
    close_time TIME,
    CONSTRAINT business_hours_weekday_range CHECK (weekday BETWEEN 1 AND 7),
    CONSTRAINT business_hours_times CHECK (
        (is_open AND open_time IS NOT NULL AND close_time IS NOT NULL AND open_time < close_time)
        OR (NOT is_open AND open_time IS NULL AND close_time IS NULL)
    )
);

-- Whole days on which the business-hours clock does not run.
CREATE TABLE holidays (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    day        DATE         NOT NULL UNIQUE,
    name       VARCHAR(100) NOT NULL,
    CONSTRAINT holidays_name_not_blank CHECK (length(btrim(name)) > 0)
);

-- Response and resolution targets per ticket priority.
CREATE TABLE sla_policies (
    priority               VARCHAR(8)  PRIMARY KEY,
    first_response_minutes INTEGER     NOT NULL,
    resolution_minutes     INTEGER     NOT NULL,
    business_hours_only    BOOLEAN     NOT NULL,
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT sla_policies_priority_check CHECK (priority IN ('URGENT', 'HIGH', 'NORMAL', 'LOW')),
    CONSTRAINT sla_policies_first_response_positive CHECK (first_response_minutes > 0),
    CONSTRAINT sla_policies_resolution_after_response CHECK (resolution_minutes >= first_response_minutes)
);

-- Sensible defaults so a fresh install works immediately.
INSERT INTO workspace_settings (id, name, time_zone) VALUES (1, 'Duedesk Support', 'Asia/Kuala_Lumpur');

INSERT INTO business_hours (weekday, is_open, open_time, close_time) VALUES
    (1, TRUE, '09:00', '18:00'),
    (2, TRUE, '09:00', '18:00'),
    (3, TRUE, '09:00', '18:00'),
    (4, TRUE, '09:00', '18:00'),
    (5, TRUE, '09:00', '18:00'),
    (6, FALSE, NULL, NULL),
    (7, FALSE, NULL, NULL);

INSERT INTO sla_policies (priority, first_response_minutes, resolution_minutes, business_hours_only) VALUES
    ('URGENT', 30, 240, FALSE),
    ('HIGH', 60, 480, TRUE),
    ('NORMAL', 240, 1620, TRUE),
    ('LOW', 480, 2700, TRUE);
