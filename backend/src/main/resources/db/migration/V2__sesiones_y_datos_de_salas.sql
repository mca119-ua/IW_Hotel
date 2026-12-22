-- V2: sesiones de usuario y datos de las salas (superficie, equipamiento y servicios)
-- Diagrama y decisiones del modelo: docs/Diagramas.md

-- ───────────── Sesiones ─────────────
-- Permite ver las sesiones abiertas, cerrar una o todas (RF-31) y «recordarme 30 días» (RNF-06).
-- Se guarda solo el hash del identificador de sesión.
CREATE TABLE sesion (
    id               BIGSERIAL PRIMARY KEY,
    usuario_id       BIGINT NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
    token_hash       VARCHAR(100) NOT NULL UNIQUE,
    dispositivo      VARCHAR(160),                        -- p. ej. Chrome · Windows
    ubicacion        VARCHAR(80),
    recordar         BOOLEAN     NOT NULL DEFAULT FALSE,
    creada_en        TIMESTAMPTZ NOT NULL DEFAULT now(),
    ultima_actividad TIMESTAMPTZ NOT NULL DEFAULT now(),
    caduca_en        TIMESTAMPTZ NOT NULL,
    cerrada_en       TIMESTAMPTZ,                         -- nulo mientras siga abierta
    CHECK (caduca_en > creada_en)
);

CREATE INDEX idx_sesion_usuario ON sesion(usuario_id);

-- ───────────── Salas ─────────────
ALTER TABLE sala ADD COLUMN superficie_m2 INT CHECK (superficie_m2 > 0);

-- Equipamiento de cada sala, para filtrar la búsqueda (RF-04).
CREATE TABLE sala_equipamiento (
    sala_id BIGINT      NOT NULL REFERENCES sala(espacio_id) ON DELETE CASCADE,
    nombre  VARCHAR(60) NOT NULL,                         -- p. ej. Proyector, Pizarra
    PRIMARY KEY (sala_id, nombre)
);

-- Servicios adicionales que ofrece cada sala (RF-41). Que el suplemento sea de ámbito SALA
-- se comprueba en el servicio, porque afecta a dos tablas.
CREATE TABLE sala_suplemento (
    sala_id       BIGINT NOT NULL REFERENCES sala(espacio_id) ON DELETE CASCADE,
    suplemento_id BIGINT NOT NULL REFERENCES suplemento(id) ON DELETE CASCADE,
    PRIMARY KEY (sala_id, suplemento_id)
);
