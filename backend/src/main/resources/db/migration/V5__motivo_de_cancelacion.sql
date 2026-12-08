-- V5: motivo opcional al cancelar una reserva (CU-15: «al cancelar, el cliente puede indicar un motivo»).
-- Diagrama y decisiones del modelo: docs/Diagramas.md
ALTER TABLE reserva ADD COLUMN motivo_cancelacion VARCHAR(300);
