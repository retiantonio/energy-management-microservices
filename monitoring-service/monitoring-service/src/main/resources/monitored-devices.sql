CREATE TABLE IF NOT EXISTS monitored_devices (
    id                     UUID PRIMARY KEY,
    name                   VARCHAR(150) NOT NULL,
    description            TEXT,
    max_energy_consumption DOUBLE PRECISION NOT NULL CHECK (max_energy_consumption >= 0),
    owner_user_id          UUID
);
