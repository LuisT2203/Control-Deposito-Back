-- El motivo "costal terminado" se generaliza a "producto terminado" (RN18): sirve
-- para cualquier producto que se descuenta de a una unidad al terminar su envase.
-- La condición deja de estar atada al detergente por nombre y pasa a ser una marca
-- en la ficha del producto. El detergente existente queda marcado.
ALTER TABLE producto
  ADD COLUMN descuenta_al_terminar BOOLEAN NOT NULL DEFAULT FALSE AFTER una_por_area;

UPDATE producto
SET descuenta_al_terminar = TRUE
WHERE nombre LIKE 'Detergente%';

ALTER TABLE movimiento
  DROP CHECK ck_movimiento_motivo;

UPDATE movimiento
SET motivo = 'PRODUCTO_TERMINADO'
WHERE motivo = 'COSTAL_TERMINADO';

ALTER TABLE movimiento
  ADD CONSTRAINT ck_movimiento_motivo
  CHECK (motivo IS NULL OR motivo IN ('VENCIMIENTO', 'DANO', 'PRODUCTO_TERMINADO', 'OTRO'));
