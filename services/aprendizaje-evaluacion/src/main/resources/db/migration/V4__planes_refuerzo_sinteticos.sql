CREATE TABLE learning_reinforcement_contexts (
    fixture_id varchar(86) PRIMARY KEY,
    sequence bigint GENERATED ALWAYS AS IDENTITY UNIQUE,
    user_id varchar(100) NOT NULL,
    simulation_id varchar(100) NOT NULL,
    payload jsonb NOT NULL,
    CHECK ((payload->>'synthetic' = 'true') IS TRUE)
);
CREATE INDEX learning_reinforcement_context_session ON learning_reinforcement_contexts(simulation_id,sequence DESC);
CREATE TABLE learning_reinforcement_plans (
    id uuid PRIMARY KEY,
    report_id uuid NOT NULL REFERENCES learning_profile_reports(id),
    report_revision integer NOT NULL CHECK(report_revision>0),
    catalog_version text NOT NULL,
    fixture_id varchar(86) NOT NULL REFERENCES learning_reinforcement_contexts(fixture_id),
    user_id varchar(100) NOT NULL,
    simulation_id varchar(100) NOT NULL,
    payload jsonb NOT NULL,
    UNIQUE(report_id,report_revision,catalog_version,fixture_id)
);
CREATE TABLE learning_reinforcement_consumer (
    id integer PRIMARY KEY CHECK(id=1),
    last_cursor bigint NOT NULL CHECK(last_cursor>=0)
);
INSERT INTO learning_reinforcement_consumer VALUES (1,0);
