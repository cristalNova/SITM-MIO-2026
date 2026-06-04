-- SITM-MIO Data Center — DDL
-- Ejecutar una vez antes de iniciar el DataCenter.
-- DROP y re-creación necesarios al migrar al modelo real de datagramas MIO.

DROP TABLE IF EXISTS datagram CASCADE;

CREATE TABLE datagram (
    id             BIGSERIAL        PRIMARY KEY,

    -- Campos originales del sensor embebido
    event_type     INTEGER          NOT NULL,
    register_date  VARCHAR(20),
    stop_id        INTEGER          NOT NULL DEFAULT -1,
    odometer       INTEGER          NOT NULL DEFAULT 0,

    -- Coordenadas crudas (× 10^7) y decimales normalizadas
    latitude_raw   INTEGER          NOT NULL,
    longitude_raw  INTEGER          NOT NULL,
    latitude       DOUBLE PRECISION NOT NULL,
    longitude      DOUBLE PRECISION NOT NULL,

    task_id        INTEGER          NOT NULL DEFAULT -1,
    line_id        INTEGER          NOT NULL,
    trip_id        INTEGER          NOT NULL DEFAULT -1,
    unknown1       BIGINT           NOT NULL DEFAULT 0,
    datagram_date  TIMESTAMP        NOT NULL,
    bus_id         INTEGER          NOT NULL,

    -- Metadato de recepción
    received_at    TIMESTAMP        NOT NULL DEFAULT NOW()
);

-- Índices requeridos (CA US04)
CREATE INDEX idx_datagram_bus_id      ON datagram(bus_id);
CREATE INDEX idx_datagram_line_id     ON datagram(line_id);
CREATE INDEX idx_datagram_date        ON datagram(datagram_date);
CREATE INDEX idx_datagram_trip_id     ON datagram(trip_id);
CREATE INDEX idx_datagram_line_date   ON datagram(line_id, datagram_date);
CREATE INDEX idx_datagram_bus_date    ON datagram(bus_id, datagram_date);
