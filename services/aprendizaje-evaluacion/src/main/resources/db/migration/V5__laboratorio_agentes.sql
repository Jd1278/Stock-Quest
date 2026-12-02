CREATE TABLE learning_agent_lab_sessions (
    id varchar(100) PRIMARY KEY,
    sequence bigint GENERATED ALWAYS AS IDENTITY UNIQUE,
    owner_id varchar(100) NOT NULL,
    request_id uuid NOT NULL,
    parent_id varchar(100) REFERENCES learning_agent_lab_sessions(id),
    payload jsonb NOT NULL,
    UNIQUE(owner_id,request_id)
);
CREATE INDEX learning_agent_lab_owner ON learning_agent_lab_sessions(owner_id,sequence DESC);
CREATE TABLE learning_agent_lab_actions (
    sequence bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    session_id varchar(100) NOT NULL REFERENCES learning_agent_lab_sessions(id),
    request_id uuid NOT NULL,
    payload jsonb NOT NULL,
    UNIQUE(session_id,request_id)
);
