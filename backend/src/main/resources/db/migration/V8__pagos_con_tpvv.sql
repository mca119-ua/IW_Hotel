-- V8: pago con tarjeta mediante el TPVV de otro grupo (CU-05, RF-15, RF-23, RF-25, issue #63)
-- Cada intento de cobro lleva su propio número de factura, que el TPVV no deja repetir. Si se corta la
-- conexión, con él se averigua si el cobro llegó a hacerse. referencia_tpvv guarda la transacción aprobada.
ALTER TABLE pago ADD COLUMN factura_tpvv  VARCHAR(30) UNIQUE;
ALTER TABLE pago ADD COLUMN intentos_tpvv INT NOT NULL DEFAULT 0;

-- Las devoluciones de esos pagos se piden al TPVV y pueden tardar: mientras tanto están pendientes.
ALTER TABLE devolucion ADD COLUMN pendiente      BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE devolucion ADD COLUMN solicitud_tpvv VARCHAR(60);

CREATE INDEX idx_devolucion_pendiente ON devolucion(id) WHERE pendiente;
