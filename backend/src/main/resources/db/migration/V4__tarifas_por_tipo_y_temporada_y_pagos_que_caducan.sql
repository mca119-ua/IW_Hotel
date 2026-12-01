-- V4: revisión del modelo con el profesor
--   1. TEMPORADA pasa a ser el nivel (baja, media, alta) y sus fechas van en TEMPORADA_PERIODO.
--   2. TARIFA se relaciona con TEMPORADA y con el TIPO_HABITACION (o la SALA): el precio
--      depende del tipo de habitación y de la temporada.
--   3. Se quita HISTORIAL_RESERVA: la reserva guarda quién y cuándo la modificó por última vez.
--   4. El pago con tarjeta caduca: si no se completa a tiempo pasa a CANCELADO.
-- Diagrama y decisiones del modelo: docs/Diagramas.md

-- ───────────── 1. Temporadas y sus periodos ─────────────
ALTER TABLE temporada RENAME TO temporada_periodo;
ALTER TABLE temporada_periodo RENAME CONSTRAINT temporada_pkey TO temporada_periodo_pkey;
ALTER TABLE temporada_periodo RENAME CONSTRAINT temporada_check TO temporada_periodo_fechas_check;
ALTER TABLE temporada_periodo RENAME CONSTRAINT temporada_daterange_excl TO temporada_periodo_sin_solapes;
ALTER SEQUENCE temporada_id_seq RENAME TO temporada_periodo_id_seq;

CREATE TABLE temporada (
    id     BIGSERIAL PRIMARY KEY,
    nivel  nivel_temporada NOT NULL UNIQUE,
    nombre VARCHAR(40)     NOT NULL
);
INSERT INTO temporada (nivel, nombre) VALUES
    ('BAJA',  'Temporada baja'),
    ('MEDIA', 'Temporada media'),
    ('ALTA',  'Temporada alta');

ALTER TABLE temporada_periodo ADD COLUMN temporada_id BIGINT REFERENCES temporada(id);
UPDATE temporada_periodo p SET temporada_id = t.id FROM temporada t WHERE t.nivel = p.nivel;
ALTER TABLE temporada_periodo ALTER COLUMN temporada_id SET NOT NULL;
ALTER TABLE temporada_periodo DROP COLUMN nivel;
CREATE INDEX idx_periodo_temporada ON temporada_periodo(temporada_id);

-- ───────────── 2. Tarifas por tipo de habitación (o sala) y temporada ─────────────
-- Precio por noche (tipo de habitación) o por hora (sala). Sala por día completo = 8 x precio por hora.
CREATE TABLE tarifa_nueva (
    id                 BIGSERIAL PRIMARY KEY,
    temporada_id       BIGINT NOT NULL REFERENCES temporada(id),
    tipo_habitacion_id BIGINT REFERENCES tipo_habitacion(id) ON DELETE CASCADE,
    sala_id            BIGINT REFERENCES sala(espacio_id) ON DELETE CASCADE,
    precio             NUMERIC(10,2) NOT NULL CHECK (precio >= 0),
    CONSTRAINT tarifa_tipo_o_sala CHECK ((tipo_habitacion_id IS NULL) <> (sala_id IS NULL)),
    CONSTRAINT tarifa_tipo_temporada_unica UNIQUE (temporada_id, tipo_habitacion_id),
    CONSTRAINT tarifa_sala_temporada_unica UNIQUE (temporada_id, sala_id)
);

-- Las habitaciones de un mismo tipo pasan a compartir precio: se toma el más repetido.
INSERT INTO tarifa_nueva (temporada_id, tipo_habitacion_id, precio)
SELECT t.id, h.tipo_id, mode() WITHIN GROUP (ORDER BY ta.precio)
  FROM tarifa ta
  JOIN habitacion h ON h.espacio_id = ta.espacio_id
  JOIN temporada t  ON t.nivel = ta.nivel
 GROUP BY t.id, h.tipo_id;

INSERT INTO tarifa_nueva (temporada_id, sala_id, precio)
SELECT t.id, ta.espacio_id, ta.precio
  FROM tarifa ta
  JOIN sala s      ON s.espacio_id = ta.espacio_id
  JOIN temporada t ON t.nivel = ta.nivel;

DROP TABLE tarifa;
ALTER TABLE tarifa_nueva RENAME TO tarifa;
ALTER TABLE tarifa RENAME CONSTRAINT tarifa_nueva_pkey TO tarifa_pkey;
ALTER TABLE tarifa RENAME CONSTRAINT tarifa_nueva_precio_check TO tarifa_precio_check;
ALTER SEQUENCE tarifa_nueva_id_seq RENAME TO tarifa_id_seq;

-- ───────────── 3. Sin historial: último cambio en la reserva ─────────────
-- modificada_por es nulo cuando el cambio lo hace el sistema (p. ej. un pago que caduca).
ALTER TABLE reserva ADD COLUMN modificada_por BIGINT REFERENCES usuario(id);
ALTER TABLE reserva ADD COLUMN modificada_en  TIMESTAMPTZ;
ALTER TABLE reserva ADD CONSTRAINT reserva_modificacion_check
    CHECK (modificada_por IS NULL OR modificada_en IS NOT NULL);

-- Se conserva el último cambio que había en el historial (lo que no sea la creación)
UPDATE reserva r
   SET modificada_por = h.usuario_id, modificada_en = h.fecha
  FROM (SELECT DISTINCT ON (reserva_id) reserva_id, usuario_id, fecha
          FROM historial_reserva
         WHERE accion <> 'CREADA'
         ORDER BY reserva_id, fecha DESC) h
 WHERE h.reserva_id = r.id;

DROP TABLE historial_reserva;

-- ───────────── 4. Pagos que caducan ─────────────
ALTER TYPE estado_pago ADD VALUE 'CANCELADO' AFTER 'RECHAZADO';

-- Solo en los pagos con tarjeta: hasta cuándo se puede completar (creación + 10 min, RF-15).
-- Pasado ese momento, una tarea programada pasa el pago a CANCELADO y la reserva a CANCELADA.
ALTER TABLE pago ADD COLUMN caduca_en TIMESTAMPTZ;
UPDATE pago p
   SET caduca_en = r.retenida_hasta
  FROM reserva r
 WHERE r.id = p.reserva_id AND p.metodo = 'TARJETA_TPVV' AND r.retenida_hasta IS NOT NULL;

CREATE INDEX idx_pago_caducidad ON pago(estado, caduca_en);
