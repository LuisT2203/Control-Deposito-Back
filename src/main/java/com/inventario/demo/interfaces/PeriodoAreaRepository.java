package com.inventario.demo.interfaces;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.inventario.demo.modelo.PeriodoArea;

public interface PeriodoAreaRepository extends JpaRepository<PeriodoArea, Integer> {

	/** El período abierto de un par área y producto, si hay. La base garantiza uno solo (D26). */
	Optional<PeriodoArea> findByAreaIdAreaAndProductoIdProductoAndFechaFinIsNull(Integer idArea, Integer idProducto);
}
