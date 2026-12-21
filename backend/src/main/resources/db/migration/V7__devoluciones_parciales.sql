-- V7: devoluciones parciales al cambiar las fechas de una reserva pagada (CU-15, RF-25, issue #77)
-- Si el total baja de lo ya cobrado, se devuelve la diferencia por el mismo método y el pago sigue PAGADO.
-- Al cancelar la reserva no se crea fila: el pago pasa a REEMBOLSADO y se devuelve lo que quedaba de él.
CREATE TABLE devolucion (
    id      BIGSERIAL PRIMARY KEY,
    pago_id BIGINT NOT NULL REFERENCES pago(id),
    importe NUMERIC(10,2) NOT NULL CHECK (importe > 0),
    fecha   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_devolucion_pago ON devolucion(pago_id);
CREATE INDEX idx_devolucion_fecha ON devolucion(fecha);
