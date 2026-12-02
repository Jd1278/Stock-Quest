CREATE TABLE learning_agent_notifications (
    session_id varchar(100) PRIMARY KEY REFERENCES learning_agent_lab_sessions(id) ON DELETE CASCADE,
    owner_id varchar(100) NOT NULL,
    attempts integer NOT NULL DEFAULT 0,
    next_attempt_at timestamptz NOT NULL DEFAULT now(),
    sent_at timestamptz,
    last_status varchar(40)
);
CREATE INDEX learning_agent_notifications_pending ON learning_agent_notifications(owner_id,next_attempt_at) WHERE sent_at IS NULL;
