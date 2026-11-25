package com.inventario.demo.interfaces;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inventario.demo.modelo.PeriodoArea;

public interface PeriodoAreaRepository extends JpaRepository<PeriodoArea, Integer> {

	/** El período abierto de un par área y producto, si hay. La base garantiza uno solo (D26). */
	Optional<PeriodoArea> findByAreaIdAreaAndProductoIdProductoAndFechaFinIsNull(Integer idArea, Integer idProducto);

	/**
	 * Períodos para la consulta. Sin filtros trae todo; la pantalla elige un área
	 * y, si quiere, un producto. El más reciente va primero dentro de cada par.
	 */
	@Query("""
			SELECT p FROM PeriodoArea p
			JOIN FETCH p.area
			JOIN FETCH p.producto
			WHERE (:idArea IS NULL OR p.area.idArea = :idArea)
			  AND (:idProducto IS NULL OR p.producto.idProducto = :idProducto)
			ORDER BY p.area.nombre ASC, p.producto.nombre ASC, p.fechaInicio ASC, p.idPeriodo ASC
			""")
	List<PeriodoArea> buscar(@Param("idArea") Integer idArea, @Param("idProducto") Integer idProducto);

	/**
	 * Los períodos que empezaron en el rango. El consolidado promedia los
	 * cerrados de este conjunto (D48) y deja afuera los que siguen en curso.
	 */
	@Query("""
			SELECT p FROM PeriodoArea p
			JOIN FETCH p.area
			WHERE p.fechaInicio BETWEEN :desde AND :hasta
			""")
	List<PeriodoArea> iniciadosEntre(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);
}
