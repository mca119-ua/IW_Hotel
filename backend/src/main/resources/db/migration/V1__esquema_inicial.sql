-- V1: esquema inicial del Hotel Imperial (PostgreSQL)
-- Diagrama y decisiones del modelo: docs/Diagramas.md
-- No modificar una migración ya aplicada: los cambios van en V2__..., V3__...

CREATE EXTENSION IF NOT EXISTS btree_gist;  -- necesaria para las restricciones EXCLUDE

CREATE TYPE rol_usuario        AS ENUM ('CLIENTE', 'RECEPCION', 'WEBMASTER');
CREATE TYPE estado_usuario     AS ENUM ('PENDIENTE_ACTIVACION', 'ACTIVO', 'DESACTIVADO');
CREATE TYPE tipo_token         AS ENUM ('ACTIVACION', 'RECUPERACION');
CREATE TYPE tipo_espacio       AS ENUM ('HABITACION', 'SALA');
CREATE TYPE nivel_temporada    AS ENUM ('BAJA', 'MEDIA', 'ALTA');
CREATE TYPE unidad_suplemento  AS ENUM ('NOCHE', 'PERSONA', 'HORA');
CREATE TYPE acceso_instalacion AS ENUM ('PUBLICO', 'SOLO_ALOJADOS');
CREATE TYPE origen_reserva     AS ENUM ('WEB', 'RECEPCION');
CREATE TYPE estado_reserva     AS ENUM ('PENDIENTE_PAGO', 'CONFIRMADA', 'CANCELADA');
CREATE TYPE metodo_pago        AS ENUM ('TARJETA_TPVV', 'EN_HOTEL');
CREATE TYPE estado_pago        AS ENUM ('PENDIENTE', 'PAGADO', 'RECHAZADO', 'REEMBOLSADO');

-- ───────────── Usuarios ─────────────
CREATE TABLE usuario (
    id               BIGSERIAL PRIMARY KEY,
    nombre           VARCHAR(80)  NOT NULL,
    apellidos        VARCHAR(120) NOT NULL,
    email            VARCHAR(160) NOT NULL UNIQUE,
    telefono         VARCHAR(25),
    fecha_nacimiento DATE,
    nacionalidad     VARCHAR(60),
    pais_residencia  VARCHAR(60),
    codigo_postal    VARCHAR(12),
    ciudad           VARCHAR(80),
    password_hash    VARCHAR(100),                       -- nulo hasta que el usuario activa su cuenta
    rol              rol_usuario    NOT NULL DEFAULT 'CLIENTE',
    estado           estado_usuario NOT NULL DEFAULT 'PENDIENTE_ACTIVACION',
    email_confirmado BOOLEAN NOT NULL DEFAULT FALSE,
    acepta_boletin   BOOLEAN NOT NULL DEFAULT FALSE,
    creado_en        TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Enlaces de un solo uso (activación de cuenta y recuperación). Se guarda solo el hash.
-- Nunca se envía una contraseña por correo.
CREATE TABLE token_acceso (
    id          BIGSERIAL PRIMARY KEY,
    usuario_id  BIGINT NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
    token_hash  VARCHAR(100) NOT NULL UNIQUE,
    tipo        tipo_token   NOT NULL,
    caduca_en   TIMESTAMPTZ  NOT NULL,
    usado       BOOLEAN      NOT NULL DEFAULT FALSE
);

-- ───────────── Espacios reservables ─────────────
CREATE TABLE espacio (
    id     BIGSERIAL PRIMARY KEY,
    tipo   tipo_espacio NOT NULL,
    activo BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE tipo_habitacion (
    id          BIGSERIAL PRIMARY KEY,
    nombre      VARCHAR(80) NOT NULL UNIQUE,
    descripcion VARCHAR(500)
);

CREATE TABLE habitacion (
    espacio_id    BIGINT PRIMARY KEY REFERENCES espacio(id) ON DELETE CASCADE,
    numero        INT  NOT NULL UNIQUE,
    planta        INT  NOT NULL,
    tipo_id       BIGINT NOT NULL REFERENCES tipo_habitacion(id),
    plazas        INT  NOT NULL CHECK (plazas > 0),
    vistas        VARCHAR(40),
    superficie_m2 INT
);

CREATE TABLE sala (
    espacio_id  BIGINT PRIMARY KEY REFERENCES espacio(id) ON DELETE CASCADE,
    nombre      VARCHAR(80) NOT NULL UNIQUE,
    aforo       INT  NOT NULL CHECK (aforo > 0),
    descripcion VARCHAR(500) NOT NULL
);

-- ───────────── Escaparate ─────────────
CREATE TABLE instalacion (
    id          BIGSERIAL PRIMARY KEY,
    nombre      VARCHAR(80)  NOT NULL,
    descripcion VARCHAR(1000),
    horario     VARCHAR(120),
    acceso      acceso_instalacion NOT NULL DEFAULT 'PUBLICO',
    orden       INT     NOT NULL DEFAULT 0,
    activa      BOOLEAN NOT NULL DEFAULT TRUE
);

-- Una foto pertenece a un espacio o a una instalación, nunca a ambos.
CREATE TABLE foto (
    id             BIGSERIAL PRIMARY KEY,
    espacio_id     BIGINT REFERENCES espacio(id) ON DELETE CASCADE,
    instalacion_id BIGINT REFERENCES instalacion(id) ON DELETE CASCADE,
    url            VARCHAR(300) NOT NULL,
    orden          INT NOT NULL DEFAULT 0,
    principal      BOOLEAN NOT NULL DEFAULT FALSE,
    CHECK ((espacio_id IS NOT NULL) <> (instalacion_id IS NOT NULL))
);

CREATE TABLE mensaje_contacto (
    id         BIGSERIAL PRIMARY KEY,
    nombre     VARCHAR(100) NOT NULL,
    email      VARCHAR(160) NOT NULL,
    mensaje    VARCHAR(2000) NOT NULL,
    enviado_en TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ───────────── Tarifas ─────────────
-- Rangos de fechas de cada temporada. El precio de cada noche/hora usa el nivel de su fecha.
CREATE TABLE temporada (
    id           BIGSERIAL PRIMARY KEY,
    nivel        nivel_temporada NOT NULL,
    fecha_inicio DATE NOT NULL,
    fecha_fin    DATE NOT NULL,
    CHECK (fecha_fin >= fecha_inicio),
    EXCLUDE USING gist (daterange(fecha_inicio, fecha_fin, '[]') WITH &&)
);

-- Precio por noche (habitaciones) o por hora (salas), según nivel de temporada.
-- Sala por día completo = 8 x precio por hora (se calcula, no se guarda).
CREATE TABLE tarifa (
    id         BIGSERIAL PRIMARY KEY,
    espacio_id BIGINT NOT NULL REFERENCES espacio(id) ON DELETE CASCADE,
    nivel      nivel_temporada NOT NULL,
    precio     NUMERIC(10,2) NOT NULL CHECK (precio >= 0),
    UNIQUE (espacio_id, nivel)
);

-- Régimen de habitación y servicios de sala.
CREATE TABLE suplemento (
    id     BIGSERIAL PRIMARY KEY,
    ambito tipo_espacio NOT NULL,
    nombre VARCHAR(80)  NOT NULL,
    precio NUMERIC(10,2) NOT NULL CHECK (precio >= 0),
    unidad unidad_suplemento NOT NULL,
    UNIQUE (ambito, nombre)
);

-- ───────────── Bloqueos ─────────────
CREATE TABLE bloqueo (
    id          BIGSERIAL PRIMARY KEY,
    espacio_id  BIGINT NOT NULL REFERENCES espacio(id),
    desde       TIMESTAMPTZ NOT NULL,
    hasta       TIMESTAMPTZ NOT NULL,
    motivo      VARCHAR(200) NOT NULL,
    creado_por  BIGINT NOT NULL REFERENCES usuario(id),
    creado_en   TIMESTAMPTZ NOT NULL DEFAULT now(),
    liberado_en TIMESTAMPTZ,                              -- nulo mientras siga activo
    CHECK (hasta > desde),
    EXCLUDE USING gist (espacio_id WITH =, tstzrange(desde, hasta) WITH &&)
        WHERE (liberado_en IS NULL)
);

-- ───────────── Reservas (una reserva = un único espacio) ─────────────
CREATE TABLE reserva (
    id                     BIGSERIAL PRIMARY KEY,
    localizador            VARCHAR(20) NOT NULL UNIQUE,    -- p. ej. IMP-2611-0042
    cliente_id             BIGINT NOT NULL REFERENCES usuario(id),
    creada_por             BIGINT NOT NULL REFERENCES usuario(id), -- el cliente (web) o recepción
    espacio_id             BIGINT NOT NULL REFERENCES espacio(id),
    origen                 origen_reserva NOT NULL,
    estado                 estado_reserva NOT NULL,
    inicio                 TIMESTAMPTZ NOT NULL,
    fin                    TIMESTAMPTZ NOT NULL,
    huespedes_o_asistentes INT NOT NULL CHECK (huespedes_o_asistentes > 0),
    precio_espacio         NUMERIC(10,2) NOT NULL,         -- tarifa de cada noche/hora, congelada
    total                  NUMERIC(10,2) NOT NULL CHECK (total >= 0), -- espacio + suplementos
    retenida_hasta         TIMESTAMPTZ,                    -- solo PENDIENTE_PAGO: creada_en + 10 min
    creada_en              TIMESTAMPTZ NOT NULL DEFAULT now(),
    cancelada_en           TIMESTAMPTZ,
    CHECK (fin > inicio),
    CHECK ((estado = 'PENDIENTE_PAGO') = (retenida_hasta IS NOT NULL)),
    -- RF-02 y RF-15: un espacio no puede tener dos reservas solapadas. Las PENDIENTE_PAGO
    -- cuentan como ocupadas (retención de 10 min); al pasar a CANCELADA se libera el espacio.
    EXCLUDE USING gist (espacio_id WITH =, tstzrange(inicio, fin) WITH &&)
        WHERE (estado IN ('PENDIENTE_PAGO', 'CONFIRMADA'))
);

CREATE TABLE reserva_suplemento (
    id              BIGSERIAL PRIMARY KEY,
    reserva_id      BIGINT NOT NULL REFERENCES reserva(id) ON DELETE CASCADE,
    suplemento_id   BIGINT NOT NULL REFERENCES suplemento(id),
    cantidad        INT NOT NULL CHECK (cantidad > 0),    -- noches, personas u horas
    precio_unitario NUMERIC(10,2) NOT NULL                -- congelado al reservar
);

CREATE TABLE pago (
    id              BIGSERIAL PRIMARY KEY,
    reserva_id      BIGINT NOT NULL REFERENCES reserva(id),
    metodo          metodo_pago NOT NULL,
    estado          estado_pago NOT NULL DEFAULT 'PENDIENTE',
    importe         NUMERIC(10,2) NOT NULL CHECK (importe >= 0),
    referencia_tpvv VARCHAR(60),
    fecha           TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE historial_reserva (
    id         BIGSERIAL PRIMARY KEY,
    reserva_id BIGINT NOT NULL REFERENCES reserva(id) ON DELETE CASCADE,
    usuario_id BIGINT NOT NULL REFERENCES usuario(id),
    fecha      TIMESTAMPTZ NOT NULL DEFAULT now(),
    accion     VARCHAR(40) NOT NULL,                      -- CREADA, MODIFICADA, CANCELADA...
    detalle    VARCHAR(500)
);

-- ───────────── Índices de consulta frecuente ─────────────
CREATE INDEX idx_reserva_cliente  ON reserva(cliente_id);
CREATE INDEX idx_reserva_estado   ON reserva(estado, retenida_hasta);  -- liberar retenciones caducadas
CREATE INDEX idx_bloqueo_espacio  ON bloqueo(espacio_id);
CREATE INDEX idx_pago_reserva     ON pago(reserva_id);

-- Liberar retenciones caducadas (lo ejecuta una tarea programada de Spring cada minuto):
--   UPDATE reserva SET estado = 'CANCELADA', retenida_hasta = NULL, cancelada_en = now()
--   WHERE estado = 'PENDIENTE_PAGO' AND retenida_hasta < now();
--
-- Nota: que un bloqueo no se pueda crear sobre un periodo con reservas activas (y que una
-- reserva no se pueda crear sobre un bloqueo activo) se comprueba en el servicio, dentro
-- de la misma transacción, porque afecta a dos tablas.
