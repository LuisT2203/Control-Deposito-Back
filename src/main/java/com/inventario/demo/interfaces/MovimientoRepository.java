package com.inventario.demo.interfaces;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.TipoEntrega;
import com.inventario.demo.modelo.TipoMovimiento;

public interface MovimientoRepository extends JpaRepository<Movimiento, Integer> {

	/**
	 * Suma por producto y por tipo. De acá sale el saldo de la lista de
	 * productos sin una consulta por fila. El signo lo aplica el servicio con
	 * TipoMovimiento, así la regla vive en un solo lugar.
	 */
	@Query("""
			SELECT m.producto.idProducto, m.tipo, SUM(m.cantidad)
			FROM Movimiento m
			GROUP BY m.producto.idProducto, m.tipo
			""")
	List<Object[]> sumasPorProducto();

	@Query("""
			SELECT m.tipo, SUM(m.cantidad)
			FROM Movimiento m
			WHERE m.producto.idProducto = :idProducto
			GROUP BY m.tipo
			""")
	List<Object[]> sumasDelProducto(@Param("idProducto") Integer idProducto);

	@Query("""
			SELECT m.tipo, SUM(m.cantidad)
			FROM Movimiento m
			WHERE m.producto.idProducto = :idProducto AND m.fecha < :fecha
			GROUP BY m.tipo
			""")
	List<Object[]> sumasAntesDe(@Param("idProducto") Integer idProducto, @Param("fecha") LocalDate fecha);

	/**
	 * Suma por lote del producto. El saldo de un lote es lo que se puede
	 * entregar de él (RN02) y se calcula, nunca se guarda.
	 */
	@Query("""
			SELECT m.lote.idLote, m.tipo, SUM(m.cantidad)
			FROM Movimiento m
			WHERE m.producto.idProducto = :idProducto AND m.lote IS NOT NULL
			GROUP BY m.lote.idLote, m.tipo
			""")
	List<Object[]> sumasPorLote(@Param("idProducto") Integer idProducto);

	/** Lo mismo que `sumasPorLote`, pero para todos los productos: alertas. */
	@Query("""
			SELECT m.lote.idLote, m.tipo, SUM(m.cantidad)
			FROM Movimiento m
			WHERE m.lote IS NOT NULL
			GROUP BY m.lote.idLote, m.tipo
			""")
	List<Object[]> sumasPorTodosLosLotes();

	/**
	 * Entregas y devoluciones con área, para armar los totales de un período.
	 * La devolución hereda el área del movimiento de origen, así que también
	 * entra. El corte de fechas lo hace el servicio, que conoce el período.
	 */
	@Query("""
			SELECT m FROM Movimiento m
			JOIN FETCH m.producto
			JOIN FETCH m.area
			WHERE m.area IS NOT NULL
			  AND m.tipo IN :tipos
			  AND (:idArea IS NULL OR m.area.idArea = :idArea)
			  AND (:idProducto IS NULL OR m.producto.idProducto = :idProducto)
			ORDER BY m.fecha ASC, m.idMovimiento ASC
			""")
	List<Movimiento> movimientosDeAreaYProducto(@Param("idArea") Integer idArea,
			@Param("idProducto") Integer idProducto, @Param("tipos") List<TipoMovimiento> tipos);

	/** Cantidades por producto y tipo para el consolidado del mes (ECUS-13). */
	@Query("""
			SELECT m.producto.idProducto, m.tipo, SUM(m.cantidad)
			FROM Movimiento m
			WHERE m.tipo IN :tipos AND m.fecha BETWEEN :desde AND :hasta
			GROUP BY m.producto.idProducto, m.tipo
			""")
	List<Object[]> consolidadoPorProducto(@Param("tipos") List<TipoMovimiento> tipos,
			@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

	/** Costo de lo entregado, con el costo del lote de cada línea (RN13). */
	@Query("""
			SELECT m.producto.idProducto, SUM(m.cantidad * m.costoUnitario)
			FROM Movimiento m
			WHERE m.tipo = :tipo AND m.fecha BETWEEN :desde AND :hasta
			GROUP BY m.producto.idProducto
			""")
	List<Object[]> costoEntregadoPorProducto(@Param("tipo") TipoMovimiento tipo,
			@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

	/** Cantidades por área y tipo; las entregas al personal no tienen área. */
	@Query("""
			SELECT m.area.idArea, m.tipo, SUM(m.cantidad)
			FROM Movimiento m
			WHERE m.area IS NOT NULL AND m.tipo IN :tipos AND m.fecha BETWEEN :desde AND :hasta
			GROUP BY m.area.idArea, m.tipo
			""")
	List<Object[]> consolidadoPorArea(@Param("tipos") List<TipoMovimiento> tipos,
			@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

	/** Cuántas entregas distintas hubo en el mes. */
	@Query("""
			SELECT COUNT(DISTINCT m.entrega.idEntrega)
			FROM Movimiento m
			WHERE m.entrega IS NOT NULL AND m.fecha BETWEEN :desde AND :hasta
			""")
	long entregasEntre(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

	@Query("""
			SELECT m
			FROM Movimiento m
			JOIN FETCH m.usuario
			LEFT JOIN FETCH m.lote
			LEFT JOIN FETCH m.area
			WHERE m.producto.idProducto = :idProducto
			  AND m.fecha BETWEEN :desde AND :hasta
			ORDER BY m.fecha ASC, m.idMovimiento ASC
			""")
	List<Movimiento> kardex(@Param("idProducto") Integer idProducto, @Param("desde") LocalDate desde,
			@Param("hasta") LocalDate hasta);

	/**
	 * Líneas de una entrega, con su producto, su área y su lote. Es el detalle
	 * del historial y la lista de la que se elige qué devolver (ECUS-05).
	 */
	@Query("""
			SELECT m
			FROM Movimiento m
			JOIN FETCH m.producto
			LEFT JOIN FETCH m.lote
			LEFT JOIN FETCH m.area
			WHERE m.entrega.idEntrega = :idEntrega
			  AND m.tipo = com.inventario.demo.modelo.TipoMovimiento.ENTREGA
			ORDER BY m.idMovimiento ASC
			""")
	List<Movimiento> deLaEntrega(@Param("idEntrega") Integer idEntrega);

	/**
	 * Última entrega de un par área + producto, para avisar si se repite dentro
	 * de las 24 horas. Usa creado_en y no fecha, que guarda solo el día.
	 */
	@Query("""
			SELECT MAX(m.creadoEn)
			FROM Movimiento m
			WHERE m.tipo = com.inventario.demo.modelo.TipoMovimiento.ENTREGA
			  AND m.area.idArea = :idArea
			  AND m.producto.idProducto = :idProducto
			""")
	LocalDateTime ultimaEntregaEn(@Param("idArea") Integer idArea, @Param("idProducto") Integer idProducto);

	/**
	 * Lo ya devuelto de cada movimiento de entrega, para controlar el tope
	 * acumulado (D18). Una devolución apunta con `id_movimiento_origen` al
	 * movimiento original, así que sumar por origen alcanza.
	 */
	@Query("""
			SELECT m.movimientoOrigen.idMovimiento, SUM(m.cantidad)
			FROM Movimiento m
			WHERE m.tipo = :tipo
			  AND m.movimientoOrigen.idMovimiento IN :ids
			GROUP BY m.movimientoOrigen.idMovimiento
			""")
	List<Object[]> sumaDevueltaPorOrigen(@Param("tipo") TipoMovimiento tipo, @Param("ids") List<Integer> ids);

	/**
	 * Totales por producto para el filtro del historial (ECUS-17). El filtro por
	 * área se aplica acá sobre la línea, que es donde vive el destino: filtrar por
	 * el baño 6 suma solo lo que fue al baño 6, no la entrega completa.
	 */
	@Query("""
			SELECT m.producto.idProducto, m.producto.nombre, m.producto.unidad,
			       SUM(m.cantidad), SUM(m.cantidad * m.costoUnitario)
			FROM Movimiento m
			WHERE m.entrega IS NOT NULL
			  AND m.tipo = com.inventario.demo.modelo.TipoMovimiento.ENTREGA
			  AND m.fecha BETWEEN :desde AND :hasta
			  AND (:tipo IS NULL OR m.entrega.tipo = :tipo)
			  AND (:idPersona IS NULL OR m.entrega.persona.idPersona = :idPersona)
			  AND (:idArea IS NULL OR m.area.idArea = :idArea)
			  AND (:idProducto IS NULL OR m.producto.idProducto = :idProducto)
			GROUP BY m.producto.idProducto, m.producto.nombre, m.producto.unidad
			ORDER BY m.producto.nombre
			""")
	List<Object[]> totalesDeEntregas(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta,
			@Param("tipo") TipoEntrega tipo, @Param("idPersona") Integer idPersona, @Param("idArea") Integer idArea,
			@Param("idProducto") Integer idProducto);

	/**
	 * Cuántas líneas y cuántos destinos tiene cada entrega del historial, en una
	 * sola consulta. `destinos` son las áreas distintas; las líneas sin área van
	 * todas a la persona y cuentan como un destino más.
	 */
	@Query("""
			SELECT m.entrega.idEntrega, COUNT(m), COUNT(DISTINCT m.area.idArea),
			       SUM(CASE WHEN m.area IS NULL THEN 1 ELSE 0 END),
			       SUM(m.cantidad * m.costoUnitario)
			FROM Movimiento m
			WHERE m.entrega.idEntrega IN :ids
			  AND m.tipo = com.inventario.demo.modelo.TipoMovimiento.ENTREGA
			GROUP BY m.entrega.idEntrega
			""")
	List<Object[]> resumenDeEntregas(@Param("ids") List<Integer> ids);
}
