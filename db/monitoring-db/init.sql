CREATE TABLE IF NOT EXISTS monitored_devices (
    id                     UUID PRIMARY KEY,
    name                   VARCHAR(150) NOT NULL,
    description            TEXT,
    max_energy_consumption DOUBLE PRECISION NOT NULL CHECK (max_energy_consumption >= 0),
    owner_user_id          UUID
);

CREATE TABLE energy_readings (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    device_id         UUID NOT NULL,
    measured_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    measurement_value NUMERIC(15, 6) NOT NULL CHECK (measurement_value >= 0),
    CONSTRAINT energy_readings_device_time_key UNIQUE (device_id, measured_at)
);

CREATE TABLE hourly_consumption (
    device_id       UUID NOT NULL,
    hour_start      TIMESTAMP WITH TIME ZONE NOT NULL,
    consumption_kwh NUMERIC NOT NULL CHECK (consumption_kwh >= 0),
    PRIMARY KEY (device_id, hour_start)
);
