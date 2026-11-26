CREATE TABLE IF NOT EXISTS synchronization_events (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    routing_key VARCHAR(40) NOT NULL,
    payload TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS synchronized_users (
    id UUID PRIMARY KEY,
    active BOOLEAN NOT NULL
);
