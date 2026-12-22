-- V6: registro durante una reserva (RF-39, RF-42, issue #73)
-- La web guarda un identificador aleatorio que devuelve el registro: con él sabe si la cuenta ya se ha
-- activado y lo canjea, una sola vez, por la sesión. Se crea siempre: si el correo ya tenía cuenta,
-- usuario_id queda a nulo y nunca llega a activarse, para no revelarlo (RNF-07).
CREATE TABLE espera_activacion (
    id                 BIGSERIAL PRIMARY KEY,
    usuario_id         BIGINT REFERENCES usuario(id) ON DELETE CASCADE,
    identificador_hash VARCHAR(100) NOT NULL UNIQUE,      -- se guarda solo el hash
    caduca_en          TIMESTAMPTZ NOT NULL,
    usada              BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_espera_activacion_usuario ON espera_activacion(usuario_id);
