package com.inventario.demo.interfaces;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.inventario.demo.modelo.Lote;

public interface LoteRepository extends JpaRepository<Lote, Integer> {

	List<Lote> findByIngresoIdIngresoOrderByIdLoteAsc(Integer idIngreso);

	List<Lote> findByProductoIdProductoOrderByFechaVencimientoAscIdLoteAsc(Integer idProducto);

	/** Los lotes que controlan vencimiento, del más próximo al más lejano. */
	List<Lote> findByFechaVencimientoIsNotNullOrderByFechaVencimientoAscIdLoteAsc();
}
