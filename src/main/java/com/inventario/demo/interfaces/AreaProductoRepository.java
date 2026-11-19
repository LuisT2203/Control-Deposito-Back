package com.inventario.demo.interfaces;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.inventario.demo.modelo.AreaProducto;

public interface AreaProductoRepository extends JpaRepository<AreaProducto, Integer> {

	@Query("""
			select ap from AreaProducto ap
			join fetch ap.producto p
			where ap.area.idArea in :idsArea
			order by p.nombre
			""")
	List<AreaProducto> porArea(Collection<Integer> idsArea);

	boolean existsByAreaIdAreaAndProductoIdProducto(Integer idArea, Integer idProducto);

	@Modifying(flushAutomatically = true)
	@Query("delete from AreaProducto ap where ap.area.idArea = :idArea")
	void borrarHabilitaciones(Integer idArea);
}
