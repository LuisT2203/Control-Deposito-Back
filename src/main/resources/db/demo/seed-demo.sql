-- ============================================================================
-- SEED DE DEMO · Depósito del colegio
-- ============================================================================
-- ADVERTENCIA: este archivo NO es una migración y NO debe correr en producción.
-- Vive en db/demo (no en db/migration), así que Flyway nunca lo aplica solo.
--
-- Qué deja listo para la reunión:
--   1. Claves de `hermana` y `mary` en Deposito2026, SIN cambio obligatorio.
--   2. Nombres del personal de demo en lugar de «Persona 1 / Persona 2».
--   3. Inventario inicial de mayo 2026: 44 productos, 963 unidades, costo 10.
--   4. Entregas de área, una entrega al personal, una devolución, una baja
--      por vencimiento, un ajuste y los períodos de área correspondientes.
--   5. Dos lotes con alerta: uno vencido y uno por vencer a 60 días.
--
-- Los vencimientos y las fechas de los movimientos son relativos a la fecha
-- en que se corre el script, para que las alertas existan siempre.
--
-- Cómo correrlo (desde deposito-api, con la base ya migrada por Flyway):
--   & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" `
--       -u root -p --default-character-set=utf8mb4 deposito_colegio `
--       -e "source src/main/resources/db/demo/seed-demo.sql"
--
-- Es re-ejecutable: borra los movimientos, lotes, ingresos, entregas y
-- períodos antes de volver a cargarlos. No toca productos, áreas, roles ni
-- habilitaciones: esos los siembra V2.
-- ============================================================================

SET NAMES utf8mb4;

-- Nombres del personal real.
-- Emma y Consuelo quedan a cargo de las áreas: 6 y 5 baños, como el
-- relevamiento, más dirección/enfermería y cocina/cosmetología.
-- Luis, Félix y Pascual son personal sin área a cargo: existen para recibir
-- entregas al personal y aparecer en el historial (criterio 17).
SET @persona_1 = 'Emma';
SET @persona_2 = 'Consuelo';

-- ----------------------------------------------------------------------------
-- 0. Limpieza de datos operativos (solo demo)
-- ----------------------------------------------------------------------------
UPDATE movimiento SET id_movimiento_origen = NULL;
DELETE FROM movimiento;
DELETE FROM periodo_area;
DELETE FROM lote;
DELETE FROM ingreso;
DELETE FROM entrega;

ALTER TABLE movimiento AUTO_INCREMENT = 1;
ALTER TABLE periodo_area AUTO_INCREMENT = 1;
ALTER TABLE lote AUTO_INCREMENT = 1;
ALTER TABLE ingreso AUTO_INCREMENT = 1;
ALTER TABLE entrega AUTO_INCREMENT = 1;

-- ----------------------------------------------------------------------------
-- 1. Accesos conocidos para la demo
-- ----------------------------------------------------------------------------
-- Mismo hash BCrypt de la semilla V2: la clave es Deposito2026.
-- debe_cambiar_clave = FALSE para entrar directo al panel en la demo.
-- En producción se deja en TRUE (comportamiento de V2).
UPDATE usuario
SET clave = '$2a$10$dJMeuvpNkBalxR59R0q4VuQnaonQgt8a4YzZ9KaAS0izTE4FKXAOy',
    debe_cambiar_clave = FALSE,
    estado = TRUE
WHERE usuario IN ('hermana', 'mary');

UPDATE usuario SET id_rol = 1 WHERE usuario = 'hermana';
UPDATE usuario SET id_rol = 2 WHERE usuario = 'mary';

-- ----------------------------------------------------------------------------
-- 2. Personal
-- ----------------------------------------------------------------------------
UPDATE persona SET nombre = @persona_1, actualizado_en = NOW(), actualizado_por = 1 WHERE id_persona = 1;
UPDATE persona SET nombre = @persona_2, actualizado_en = NOW(), actualizado_por = 1 WHERE id_persona = 2;

INSERT IGNORE INTO persona (id_persona, nombre) VALUES (3, 'Luis'), (4, 'Félix'), (5, 'Pascual');
UPDATE persona SET nombre = 'Luis',    actualizado_en = NOW(), actualizado_por = 1 WHERE id_persona = 3;
UPDATE persona SET nombre = 'Félix',   actualizado_en = NOW(), actualizado_por = 1 WHERE id_persona = 4;
UPDATE persona SET nombre = 'Pascual', actualizado_en = NOW(), actualizado_por = 1 WHERE id_persona = 5;

-- Áreas a cargo: Emma los baños 1 a 6, dirección y enfermería.
UPDATE area SET id_persona = 1, actualizado_en = NOW(), actualizado_por = 1
WHERE tipo = 'BANO' AND CAST(numero AS UNSIGNED) BETWEEN 1 AND 6;

UPDATE area SET id_persona = 1, actualizado_en = NOW(), actualizado_por = 1
WHERE nombre IN ('Baño de dirección', 'Enfermería');

-- Consuelo los baños 7 a 11, cocina y cosmetología.
UPDATE area SET id_persona = 2, actualizado_en = NOW(), actualizado_por = 1
WHERE tipo = 'BANO' AND CAST(numero AS UNSIGNED) BETWEEN 7 AND 11;

UPDATE area SET id_persona = 2, actualizado_en = NOW(), actualizado_por = 1
WHERE nombre IN ('Cocina', 'Cosmetología');

-- ----------------------------------------------------------------------------
-- 3. Inventario inicial: 44 productos con cantidad, 963 unidades (mayo 2026)
--    Se omite lo que el conteo real dejó en cero: bolsas 240 kg x 100 y
--    rollo de trapeador. El costo unitario es 10, como el conteo de mayo.
-- ----------------------------------------------------------------------------
INSERT INTO ingreso (fecha, id_usuario, observacion, es_inicial)
VALUES ('2026-05-31', 1, 'Inventario inicial del depósito · mayo 2026', TRUE);
SET @id_inicial = LAST_INSERT_ID();

INSERT INTO lote (id_producto, id_ingreso, costo_unitario, fecha_vencimiento, cantidad_inicial)
SELECT p.id_producto, @id_inicial, 10.00, d.vence, d.cantidad
FROM (
            SELECT 'Papel higiénico · paquete x 4 unidades'                 AS nombre,  144 AS cantidad, CAST(NULL AS DATE) AS vence
  UNION ALL SELECT 'Rollos de papel toalla',                                              25, NULL
  UNION ALL SELECT 'Jabón líquido para manos · botella x 4 L',                             5, DATE_ADD(CURDATE(), INTERVAL 25 DAY)
  UNION ALL SELECT 'Detergente Marsella · bolsa',                                          7, DATE_ADD(CURDATE(), INTERVAL 400 DAY)
  UNION ALL SELECT 'Ambientador · bidón',                                                  1, DATE_ADD(CURDATE(), INTERVAL 300 DAY)
  UNION ALL SELECT 'Bolsas 26 x 40 · paquete x 100 unidades',                             87, NULL
  UNION ALL SELECT 'Bolsas 20 x 30 · paquete x 100 unidades',                             80, NULL
  UNION ALL SELECT 'Bolsas 240 kg · caja x 10 unidades',                                   7, NULL
  UNION ALL SELECT 'Bolsas 140 kg · caja x 10 unidades',                                   4, NULL
  UNION ALL SELECT 'Bolsas 140 kg · paquete x 100 unidades',                               8, NULL
  UNION ALL SELECT 'Bolsa con soga',                                                       1, NULL
  UNION ALL SELECT 'Papelera de aluminio',                                                 1, NULL
  UNION ALL SELECT 'Trapeadores absorbentes',                                              2, NULL
  UNION ALL SELECT 'Tachos pequeños para basura',                                         16, NULL
  UNION ALL SELECT 'Plumeros de tela',                                                    11, NULL
  UNION ALL SELECT 'Jabón Bolívar / Bebé',                                                47, DATE_ADD(CURDATE(), INTERVAL 500 DAY)
  UNION ALL SELECT 'Barras de jabón Marsella',                                            16, DATE_ADD(CURDATE(), INTERVAL 450 DAY)
  UNION ALL SELECT 'Desatorador de baño',                                                 28, NULL
  UNION ALL SELECT 'Pares de guantes de cuerina para carga',                               4, NULL
  UNION ALL SELECT 'Dispensadores de papel toalla',                                        6, NULL
  UNION ALL SELECT 'Dispensadores de papel higiénico',                                     2, NULL
  UNION ALL SELECT 'Dispensadores de jabón de espuma',                                     7, NULL
  UNION ALL SELECT 'Escobas',                                                             18, NULL
  UNION ALL SELECT 'Jabón de espuma para baños · caja x 6 unidades',                       9, DATE_ADD(CURDATE(), INTERVAL 200 DAY)
  UNION ALL SELECT 'Lejía en botella',                                                     7, DATE_SUB(CURDATE(), INTERVAL 30 DAY)
  UNION ALL SELECT 'Hisopos de inodoro',                                                  39, NULL
  UNION ALL SELECT 'Bidones de cera líquida · 3 L',                                        5, DATE_ADD(CURDATE(), INTERVAL 365 DAY)
  UNION ALL SELECT 'Bidones de limpiavidrios',                                             5, DATE_ADD(CURDATE(), INTERVAL 365 DAY)
  UNION ALL SELECT 'Botaderos de agua',                                                   12, NULL
  UNION ALL SELECT 'Bolsas de 220 litros',                                                20, NULL
  UNION ALL SELECT 'Limpiatodo aromatizado · botella x 4 L',                               2, DATE_ADD(CURDATE(), INTERVAL 180 DAY)
  UNION ALL SELECT 'Lava vajilla · bidón x 4 L',                                           1, DATE_ADD(CURDATE(), INTERVAL 240 DAY)
  UNION ALL SELECT 'Rollos de bolsas de 140 litros',                                      46, NULL
  UNION ALL SELECT 'Recogedores',                                                         13, NULL
  UNION ALL SELECT 'Escobillones para pared · mango largo',                                2, NULL
  UNION ALL SELECT 'Galoneras de cera líquida verde para piso',                            4, DATE_ADD(CURDATE(), INTERVAL 365 DAY)
  UNION ALL SELECT 'Pares de guantes Virutex · tallas 7, 8 y 9',                          19, NULL
  UNION ALL SELECT 'Pares de guantes de jebe · tallas 7 y 8',                             17, NULL
  UNION ALL SELECT 'Paño amarillo',                                                       70, NULL
  UNION ALL SELECT 'Paño de microfibra · 40 x 40 y 29 x 29',                              53, NULL
  UNION ALL SELECT 'Paquetes de bolsa de 220 L · x 50 unidades',                          20, NULL
  UNION ALL SELECT 'Scotch-Brite multiusos cocina con esponja · 2 en 1',                  36, NULL
  UNION ALL SELECT 'Scotch-Brite multiusos cocina',                                       10, NULL
  UNION ALL SELECT 'Rollos de bolsas de 140 litros · x 25 unidades',                      46, NULL
) d
JOIN producto p ON p.nombre = d.nombre;

-- Una línea de INGRESO por lote, con la fecha del inventario inicial.
INSERT INTO movimiento (tipo, fecha, id_producto, id_lote, cantidad, costo_unitario, id_usuario, observacion)
SELECT 'INGRESO', i.fecha, l.id_producto, l.id_lote, l.cantidad_inicial, l.costo_unitario,
       i.id_usuario, 'Inventario inicial · mayo 2026'
FROM lote l
JOIN ingreso i ON i.id_ingreso = l.id_ingreso
WHERE l.id_ingreso = @id_inicial;

-- ----------------------------------------------------------------------------
-- 4. Entrega de área 1 (hace 10 días): baños y cocina
-- ----------------------------------------------------------------------------
INSERT INTO entrega (tipo, fecha, id_persona, id_usuario, observacion)
VALUES ('AREA', DATE_SUB(CURDATE(), INTERVAL 10 DAY), 1, 2, 'Reposición semanal de baños y cocina');
SET @e1 = LAST_INSERT_ID();

INSERT INTO movimiento (tipo, fecha, id_producto, id_lote, cantidad, costo_unitario,
                        id_entrega, id_area, id_usuario)
SELECT 'ENTREGA', e.fecha, p.id_producto, l.id_lote, d.cantidad, l.costo_unitario,
       e.id_entrega, a.id_area, e.id_usuario
FROM entrega e
JOIN (
            SELECT 'Baño 1' AS area, 'Papel higiénico · paquete x 4 unidades' AS prod, 1 AS cantidad
  UNION ALL SELECT 'Baño 1', 'Rollos de papel toalla',                              1
  UNION ALL SELECT 'Baño 2', 'Papel higiénico · paquete x 4 unidades',              1
  UNION ALL SELECT 'Cocina', 'Rollos de papel toalla',                              1
) d ON TRUE
JOIN area a ON a.nombre = d.area
JOIN producto p ON p.nombre = d.prod
JOIN lote l ON l.id_producto = p.id_producto AND l.id_ingreso = @id_inicial
WHERE e.id_entrega = @e1;

-- ----------------------------------------------------------------------------
-- 5. Entrega de área 2 (hace 5 días): cierra los períodos de la anterior
-- ----------------------------------------------------------------------------
INSERT INTO entrega (tipo, fecha, id_persona, id_usuario, observacion)
VALUES ('AREA', DATE_SUB(CURDATE(), INTERVAL 5 DAY), 1, 2, 'Reposición de mitad de semana');
SET @e2 = LAST_INSERT_ID();

INSERT INTO movimiento (tipo, fecha, id_producto, id_lote, cantidad, costo_unitario,
                        id_entrega, id_area, id_usuario)
SELECT 'ENTREGA', e.fecha, p.id_producto, l.id_lote, d.cantidad, l.costo_unitario,
       e.id_entrega, a.id_area, e.id_usuario
FROM entrega e
JOIN (
            SELECT 'Baño 1' AS area, 'Papel higiénico · paquete x 4 unidades' AS prod, 1 AS cantidad
  UNION ALL SELECT 'Baño 2', 'Papel higiénico · paquete x 4 unidades',              1
  UNION ALL SELECT 'Cocina', 'Rollos de papel toalla',                              1
) d ON TRUE
JOIN area a ON a.nombre = d.area
JOIN producto p ON p.nombre = d.prod
JOIN lote l ON l.id_producto = p.id_producto AND l.id_ingreso = @id_inicial
WHERE e.id_entrega = @e2;

-- ----------------------------------------------------------------------------
-- 6. Entrega al personal (hace 2 días): sin área y sin período (D45, RN37)
--    Deja el lava vajilla en cero para que aparezca la alerta de stock mínimo.
-- ----------------------------------------------------------------------------
INSERT INTO entrega (tipo, fecha, id_persona, id_usuario, observacion)
VALUES ('PERSONAL', DATE_SUB(CURDATE(), INTERVAL 2 DAY), 3, 2, 'Pedido del personal de mantenimiento');
SET @e3 = LAST_INSERT_ID();

INSERT INTO movimiento (tipo, fecha, id_producto, id_lote, cantidad, costo_unitario,
                        id_entrega, id_area, id_usuario)
SELECT 'ENTREGA', e.fecha, p.id_producto, l.id_lote, d.cantidad, l.costo_unitario,
       e.id_entrega, NULL, e.id_usuario
FROM entrega e
JOIN (
            SELECT 'Lava vajilla · bidón x 4 L' AS prod, 1 AS cantidad
  UNION ALL SELECT 'Pares de guantes de jebe · tallas 7 y 8', 2
) d ON TRUE
JOIN producto p ON p.nombre = d.prod
JOIN lote l ON l.id_producto = p.id_producto AND l.id_ingreso = @id_inicial
WHERE e.id_entrega = @e3;

-- ----------------------------------------------------------------------------
-- 7. Períodos de área (ECUS-11): el siguiente cierre abre el nuevo (D30)
-- ----------------------------------------------------------------------------
-- Baño 1 · papel higiénico: cerrado a los 5 días y abierto de nuevo.
INSERT INTO periodo_area (id_area, id_producto, fecha_inicio, fecha_fin, actualizado_en, actualizado_por)
SELECT a.id_area, p.id_producto, DATE_SUB(CURDATE(), INTERVAL 10 DAY), DATE_SUB(CURDATE(), INTERVAL 5 DAY), NOW(), 2
FROM area a, producto p
WHERE a.nombre = 'Baño 1' AND p.nombre = 'Papel higiénico · paquete x 4 unidades';

INSERT INTO periodo_area (id_area, id_producto, fecha_inicio, fecha_fin, actualizado_en, actualizado_por)
SELECT a.id_area, p.id_producto, DATE_SUB(CURDATE(), INTERVAL 5 DAY), NULL, NOW(), 2
FROM area a, producto p
WHERE a.nombre = 'Baño 1' AND p.nombre = 'Papel higiénico · paquete x 4 unidades';

-- Baño 1 · papel toalla: abierto desde la primera entrega.
INSERT INTO periodo_area (id_area, id_producto, fecha_inicio, fecha_fin, actualizado_en, actualizado_por)
SELECT a.id_area, p.id_producto, DATE_SUB(CURDATE(), INTERVAL 10 DAY), NULL, NOW(), 2
FROM area a, producto p
WHERE a.nombre = 'Baño 1' AND p.nombre = 'Rollos de papel toalla';

-- Baño 2 · papel higiénico: cerrado y abierto.
INSERT INTO periodo_area (id_area, id_producto, fecha_inicio, fecha_fin, actualizado_en, actualizado_por)
SELECT a.id_area, p.id_producto, DATE_SUB(CURDATE(), INTERVAL 10 DAY), DATE_SUB(CURDATE(), INTERVAL 5 DAY), NOW(), 2
FROM area a, producto p
WHERE a.nombre = 'Baño 2' AND p.nombre = 'Papel higiénico · paquete x 4 unidades';

INSERT INTO periodo_area (id_area, id_producto, fecha_inicio, fecha_fin, actualizado_en, actualizado_por)
SELECT a.id_area, p.id_producto, DATE_SUB(CURDATE(), INTERVAL 5 DAY), NULL, NOW(), 2
FROM area a, producto p
WHERE a.nombre = 'Baño 2' AND p.nombre = 'Papel higiénico · paquete x 4 unidades';

-- Cocina · papel toalla: cerrado y abierto.
INSERT INTO periodo_area (id_area, id_producto, fecha_inicio, fecha_fin, actualizado_en, actualizado_por)
SELECT a.id_area, p.id_producto, DATE_SUB(CURDATE(), INTERVAL 10 DAY), DATE_SUB(CURDATE(), INTERVAL 5 DAY), NOW(), 2
FROM area a, producto p
WHERE a.nombre = 'Cocina' AND p.nombre = 'Rollos de papel toalla';

INSERT INTO periodo_area (id_area, id_producto, fecha_inicio, fecha_fin, actualizado_en, actualizado_por)
SELECT a.id_area, p.id_producto, DATE_SUB(CURDATE(), INTERVAL 5 DAY), NULL, NOW(), 2
FROM area a, producto p
WHERE a.nombre = 'Cocina' AND p.nombre = 'Rollos de papel toalla';

-- ----------------------------------------------------------------------------
-- 8. Devolución de sobrante del Baño 1 (hace 4 días)
-- ----------------------------------------------------------------------------
INSERT INTO movimiento (tipo, fecha, id_producto, id_lote, cantidad, costo_unitario,
                        id_entrega, id_area, id_usuario, id_movimiento_origen, observacion)
SELECT 'DEVOLUCION', DATE_SUB(CURDATE(), INTERVAL 4 DAY), m.id_producto, m.id_lote, 1,
       m.costo_unitario, m.id_entrega, m.id_area, 2, m.id_movimiento,
       'Sobrante: el rollo no se usó'
FROM movimiento m
JOIN producto p ON p.id_producto = m.id_producto
JOIN area a ON a.id_area = m.id_area
WHERE m.id_entrega = @e1
  AND m.tipo = 'ENTREGA'
  AND p.nombre = 'Rollos de papel toalla'
  AND a.nombre = 'Baño 1';

-- ----------------------------------------------------------------------------
-- 9. Baja por vencimiento (hace 3 días): 2 lejías del lote vencido
--    Quedan 5 en ese lote, así que la alerta de vencido sigue visible.
-- ----------------------------------------------------------------------------
INSERT INTO movimiento (tipo, motivo, fecha, id_producto, id_lote, cantidad, costo_unitario,
                        id_usuario, observacion)
SELECT 'BAJA', 'VENCIMIENTO', DATE_SUB(CURDATE(), INTERVAL 3 DAY), l.id_producto, l.id_lote,
       2, l.costo_unitario, 1, 'Lejía vencida: se descarta'
FROM lote l
JOIN producto p ON p.id_producto = l.id_producto
WHERE p.nombre = 'Lejía en botella'
  AND l.id_ingreso = @id_inicial;

-- ----------------------------------------------------------------------------
-- 10. Ajuste de recuento (ayer): 3 hisopos que no estaban contados
-- ----------------------------------------------------------------------------
INSERT INTO movimiento (tipo, fecha, id_producto, id_lote, cantidad, costo_unitario,
                        id_usuario, observacion)
SELECT 'AJUSTE_MAS', DATE_SUB(CURDATE(), INTERVAL 1 DAY), l.id_producto, l.id_lote,
       3, l.costo_unitario, 1, 'Recuento: aparecieron 3 hisopos en el estante'
FROM lote l
JOIN producto p ON p.id_producto = l.id_producto
WHERE p.nombre = 'Hisopos de inodoro'
  AND l.id_ingreso = @id_inicial;

-- ----------------------------------------------------------------------------
-- 11. Verificación
-- ----------------------------------------------------------------------------
SELECT 'Inventario inicial' AS control, SUM(cantidad_inicial) AS unidades, COUNT(*) AS lotes
FROM lote WHERE id_ingreso = @id_inicial
UNION ALL
SELECT 'Saldos con stock', COUNT(*), NULL FROM (
  SELECT p.id_producto
  FROM producto p
  LEFT JOIN movimiento m ON m.id_producto = p.id_producto
  GROUP BY p.id_producto
  HAVING SUM(CASE m.tipo
               WHEN 'ENTREGA' THEN -m.cantidad
               WHEN 'BAJA' THEN -m.cantidad
               WHEN 'AJUSTE_MENOS' THEN -m.cantidad
               ELSE m.cantidad END) > 0
) s
UNION ALL
SELECT 'Movimientos', COUNT(*), NULL FROM movimiento
UNION ALL
SELECT 'Períodos abiertos', COUNT(*), NULL FROM periodo_area WHERE fecha_fin IS NULL;
