package com.inventario.demo.interfaces;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inventario.demo.modelo.Entrega;
import com.inventario.demo.modelo.TipoEntrega;

public interface EntregaRepository extends JpaRepository<Entrega, Integer> {

	/**
	 * Historial de entregas (RF21). El filtro por área y por producto se resuelve
	 * sobre las líneas con EXISTS: el destino vive en cada movimiento y no en la
	 * cabecera, así una entrega con seis baños aparece al filtrar por cualquiera
	 * de los seis (D42). Las fechas llegan siempre completas: el servicio pone
	 * los extremos que faltan.
	 */
	@Query("""
			SELECT DISTINCT e
			FROM Entrega e
			JOIN FETCH e.persona
			JOIN FETCH e.usuario
			WHERE e.fecha BETWEEN :desde AND :hasta
			  AND (:tipo IS NULL OR e.tipo = :tipo)
			  AND (:idPersona IS NULL OR e.persona.idPersona = :idPersona)
			  AND (:idArea IS NULL OR EXISTS (
			      SELECT 1 FROM Movimiento m WHERE m.entrega = e AND m.area.idArea = :idArea))
			  AND (:idProducto IS NULL OR EXISTS (
			      SELECT 1 FROM Movimiento m WHERE m.entrega = e AND m.producto.idProducto = :idProducto))
			ORDER BY e.fecha DESC, e.idEntrega DESC
			""")
	List<Entrega> buscar(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta,
			@Param("tipo") TipoEntrega tipo, @Param("idPersona") Integer idPersona, @Param("idArea") Integer idArea,
			@Param("idProducto") Integer idProducto);
}
