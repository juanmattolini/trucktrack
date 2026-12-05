CREATE TABLE passenger_boarding_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    client_event_id UUID NOT NULL UNIQUE,
    trip_id UUID NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    driver_id UUID NOT NULL,
    truck_id UUID NOT NULL REFERENCES trucks(id),
    document_ciphertext TEXT NOT NULL,
    document_fingerprint VARCHAR(64) NOT NULL,
    document_last_four VARCHAR(4) NOT NULL,
    sector VARCHAR(100) NOT NULL,
    shift VARCHAR(50) NOT NULL,
    latitude NUMERIC(10, 7) NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude NUMERIC(10, 7) NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    capture_method VARCHAR(10) NOT NULL CHECK (capture_method IN ('SCAN', 'MANUAL')),
    captured_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_passenger_event_trip_document UNIQUE (trip_id, document_fingerprint)
);

CREATE INDEX idx_passenger_events_trip_time
    ON passenger_boarding_events (trip_id, captured_at DESC);
CREATE INDEX idx_passenger_events_truck_time
    ON passenger_boarding_events (truck_id, captured_at DESC);

COMMENT ON TABLE passenger_boarding_events IS
    'Passenger boarding events; document ciphertext and keyed fingerprint are never returned by API.';
