-- El inventario inicial es un ingreso de apertura y se carga una sola vez (RF11).
-- La columna generada deja el índice único solo para la fila marcada, igual que
-- periodo_area.abierto (D26): así la base impide un segundo inventario inicial
-- aunque dos personas confirmen a la vez.
ALTER TABLE ingreso
  ADD COLUMN es_inicial BOOLEAN NOT NULL DEFAULT FALSE AFTER observacion;

ALTER TABLE ingreso
  ADD COLUMN unico_inicial TINYINT GENERATED ALWAYS AS (IF(es_inicial, 1, NULL)) STORED,
  ADD CONSTRAINT uq_inventario_inicial UNIQUE (unico_inicial);
