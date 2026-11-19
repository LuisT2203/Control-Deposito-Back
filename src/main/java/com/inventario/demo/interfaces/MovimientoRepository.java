package com.inventario.demo.interfaces;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inventario.demo.modelo.Movimiento;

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
}
