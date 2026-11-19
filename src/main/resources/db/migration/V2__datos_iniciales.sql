-- Datos iniciales del deposito.
-- Los dos usuarios entran con la clave temporal Deposito2026 y deben cambiarla al primer ingreso.
-- Los nombres de los responsables son marcadores: la hermana los corrige desde la pantalla de areas.

INSERT INTO rol (id_rol, nombre_rol, descripcion) VALUES
  (1, 'ADMIN', 'Hermana: ingresos, ajustes, cierres y usuarios'),
  (2, 'USER', 'Mary: entregas, devoluciones, bajas y consultas');

INSERT INTO usuario (id_usu, usuario, clave, estado, id_rol, debe_cambiar_clave) VALUES
  (1, 'hermana', '$2a$10$dJMeuvpNkBalxR59R0q4VuQnaonQgt8a4YzZ9KaAS0izTE4FKXAOy', TRUE, 1, TRUE),
  (2, 'mary',    '$2a$10$dJMeuvpNkBalxR59R0q4VuQnaonQgt8a4YzZ9KaAS0izTE4FKXAOy', TRUE, 2, TRUE);

INSERT INTO responsable (id_responsable, nombre) VALUES
  (1, 'Responsable 1'),
  (2, 'Responsable 2');

INSERT INTO area (id_area, nombre, tipo, numero, id_responsable) VALUES
  (1,  'Baño 1',              'BANO',         '1',  1),
  (2,  'Baño 2',              'BANO',         '2',  1),
  (3,  'Baño 3',              'BANO',         '3',  1),
  (4,  'Baño 4',              'BANO',         '4',  1),
  (5,  'Baño 5',              'BANO',         '5',  1),
  (6,  'Baño 6',              'BANO',         '6',  1),
  (7,  'Baño 7',              'BANO',         '7',  2),
  (8,  'Baño 8',              'BANO',         '8',  2),
  (9,  'Baño 9',              'BANO',         '9',  2),
  (10, 'Baño 10',             'BANO',         '10', 2),
  (11, 'Baño 11',             'BANO',         '11', 2),
  (12, 'Baño de dirección',   'BANO',         NULL, 1),
  (13, 'Enfermería',          'ENFERMERIA',   NULL, 1),
  (14, 'Cocina',              'COCINA',       NULL, 2),
  (15, 'Cosmetología',        'COSMETOLOGIA', NULL, 2);

INSERT INTO producto (id_producto, nombre, unidad, stock_minimo, controla_vencimiento, una_por_area, activo, actualizado_en, actualizado_por) VALUES
  (1, 'Papel higiénico doble hoja',   'UND',    20, FALSE, TRUE,  TRUE, NOW(), 1),
  (2, 'Papel toalla interfoliada',    'UND',    20, FALSE, TRUE,  TRUE, NOW(), 1),
  (3, 'Jabón líquido para manos',     'LT',      4, TRUE,  TRUE,  TRUE, NOW(), 1),
  (4, 'Detergente en polvo',          'COSTAL',  2, TRUE,  FALSE, TRUE, NOW(), 1),
  (5, 'Ambientador en aerosol',       'UND',     3, TRUE,  FALSE, TRUE, NOW(), 1);

-- RN33: los baños, enfermería y el baño de dirección llevan papel higiénico, papel toalla y jabón.
INSERT INTO area_producto (id_area, id_producto)
SELECT a.id_area, p.id_producto
FROM area a
CROSS JOIN producto p
WHERE a.tipo IN ('BANO', 'ENFERMERIA')
  AND p.id_producto IN (1, 2, 3);

-- RN33: cocina y cosmetología solo llevan papel toalla.
INSERT INTO area_producto (id_area, id_producto)
SELECT a.id_area, p.id_producto
FROM area a
CROSS JOIN producto p
WHERE a.tipo IN ('COCINA', 'COSMETOLOGIA')
  AND p.id_producto = 2;
