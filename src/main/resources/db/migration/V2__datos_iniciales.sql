-- Datos iniciales del deposito.
-- Los dos usuarios entran con la clave temporal Deposito2026 y deben cambiarla al primer ingreso.
-- Los nombres del personal son marcadores: la hermana los corrige desde la pantalla de areas.

INSERT INTO rol (id_rol, nombre_rol, descripcion) VALUES
  (1, 'ADMIN', 'Hermana: ingresos, ajustes, cierres y usuarios'),
  (2, 'USER', 'Mary: entregas, devoluciones, bajas y consultas');

INSERT INTO usuario (id_usu, usuario, clave, estado, id_rol, debe_cambiar_clave) VALUES
  (1, 'hermana', '$2a$10$dJMeuvpNkBalxR59R0q4VuQnaonQgt8a4YzZ9KaAS0izTE4FKXAOy', TRUE, 1, TRUE),
  (2, 'mary',    '$2a$10$dJMeuvpNkBalxR59R0q4VuQnaonQgt8a4YzZ9KaAS0izTE4FKXAOy', TRUE, 2, TRUE);

INSERT INTO persona (id_persona, nombre) VALUES
  (1, 'Persona 1'),
  (2, 'Persona 2');

INSERT INTO area (id_area, nombre, tipo, numero, id_persona) VALUES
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
  (1,  'Papel higiénico · paquete x 4 unidades',              'UND',    20, FALSE, TRUE,  TRUE, NOW(), 1),
  (2,  'Rollos de papel toalla',                               'UND',    20, FALSE, TRUE,  TRUE, NOW(), 1),
  (3,  'Jabón líquido para manos · botella x 4 L',             'LT',      2, TRUE,  TRUE,  TRUE, NOW(), 1),
  (4,  'Detergente Marsella · bolsa',                          'COSTAL',  2, TRUE,  FALSE, TRUE, NOW(), 1),
  (5,  'Ambientador · bidón',                                  'UND',     1, TRUE,  FALSE, TRUE, NOW(), 1),
  (6,  'Bolsas 26 x 40 · paquete x 100 unidades',              'UND',    10, FALSE, FALSE, TRUE, NOW(), 1),
  (7,  'Bolsas 20 x 30 · paquete x 100 unidades',              'UND',    10, FALSE, FALSE, TRUE, NOW(), 1),
  (8,  'Bolsas 240 kg · paquete x 100 unidades',               'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (9,  'Bolsas 240 kg · caja x 10 unidades',                   'UND',     2, FALSE, FALSE, TRUE, NOW(), 1),
  (10, 'Bolsas 140 kg · caja x 10 unidades',                   'UND',     2, FALSE, FALSE, TRUE, NOW(), 1),
  (11, 'Bolsas 140 kg · paquete x 100 unidades',               'UND',     5, FALSE, FALSE, TRUE, NOW(), 1),
  (12, 'Bolsa con soga',                                       'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (13, 'Papelera de aluminio',                                 'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (14, 'Trapeadores absorbentes',                              'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (15, 'Tachos pequeños para basura',                          'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (16, 'Plumeros de tela',                                     'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (17, 'Jabón Bolívar / Bebé',                                 'UND',    12, TRUE,  FALSE, TRUE, NOW(), 1),
  (18, 'Barras de jabón Marsella',                             'UND',     8, TRUE,  FALSE, TRUE, NOW(), 1),
  (19, 'Desatorador de baño',                                  'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (20, 'Pares de guantes de cuerina para carga',               'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (21, 'Dispensadores de papel toalla',                        'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (22, 'Dispensadores de papel higiénico',                     'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (23, 'Dispensadores de jabón de espuma',                     'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (24, 'Escobas',                                              'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (25, 'Jabón de espuma para baños · caja x 6 unidades',       'UND',     3, TRUE,  FALSE, TRUE, NOW(), 1),
  (26, 'Lejía en botella',                                     'UND',     4, TRUE,  FALSE, TRUE, NOW(), 1),
  (27, 'Hisopos de inodoro',                                   'UND',    10, FALSE, FALSE, TRUE, NOW(), 1),
  (28, 'Rollo de trapeador',                                   'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (29, 'Bidones de cera líquida · 3 L',                        'UND',     2, TRUE,  FALSE, TRUE, NOW(), 1),
  (30, 'Bidones de limpiavidrios',                             'UND',     2, TRUE,  FALSE, TRUE, NOW(), 1),
  (31, 'Botaderos de agua',                                    'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (32, 'Bolsas de 220 litros',                                 'UND',    10, FALSE, FALSE, TRUE, NOW(), 1),
  (33, 'Limpiatodo aromatizado · botella x 4 L',               'UND',     1, TRUE,  FALSE, TRUE, NOW(), 1),
  (34, 'Lava vajilla · bidón x 4 L',                           'UND',     1, TRUE,  FALSE, TRUE, NOW(), 1),
  (35, 'Rollos de bolsas de 140 litros',                       'UND',    10, FALSE, FALSE, TRUE, NOW(), 1),
  (36, 'Recogedores',                                          'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (37, 'Escobillones para pared · mango largo',                'UND',     0, FALSE, FALSE, TRUE, NOW(), 1),
  (38, 'Galoneras de cera líquida verde para piso',            'UND',     1, TRUE,  FALSE, TRUE, NOW(), 1),
  (39, 'Pares de guantes Virutex · tallas 7, 8 y 9',           'UND',     6, FALSE, FALSE, TRUE, NOW(), 1),
  (40, 'Pares de guantes de jebe · tallas 7 y 8',              'UND',     6, FALSE, FALSE, TRUE, NOW(), 1),
  (41, 'Paño amarillo',                                        'UND',    20, FALSE, FALSE, TRUE, NOW(), 1),
  (42, 'Paño de microfibra · 40 x 40 y 29 x 29',               'UND',    20, FALSE, FALSE, TRUE, NOW(), 1),
  (43, 'Paquetes de bolsa de 220 L · x 50 unidades',           'UND',     5, FALSE, FALSE, TRUE, NOW(), 1),
  (44, 'Scotch-Brite multiusos cocina con esponja · 2 en 1',   'UND',    10, FALSE, FALSE, TRUE, NOW(), 1),
  (45, 'Scotch-Brite multiusos cocina',                        'UND',     6, FALSE, FALSE, TRUE, NOW(), 1),
  (46, 'Rollos de bolsas de 140 litros · x 25 unidades',       'UND',    10, FALSE, FALSE, TRUE, NOW(), 1);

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
