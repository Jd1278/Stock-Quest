CREATE TABLE learning_profile_reports (
    id uuid PRIMARY KEY,
    simulation_id text NOT NULL,
    user_id text NOT NULL,
    model_version text NOT NULL,
    revision integer NOT NULL CHECK (revision > 0),
    payload jsonb NOT NULL,
    UNIQUE (simulation_id, model_version)
);
CREATE INDEX learning_profile_reports_user ON learning_profile_reports(user_id);
-- Registro inmutable para el futuro consumidor; cursor durable, entrega por consulta.
CREATE TABLE learning_profile_events (
    sequence bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    report_id uuid NOT NULL REFERENCES learning_profile_reports(id),
    revision integer NOT NULL,
    payload jsonb NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (report_id, revision)
);
