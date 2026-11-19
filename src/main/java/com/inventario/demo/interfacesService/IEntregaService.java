package com.inventario.demo.interfacesService;

import java.time.LocalDate;
import java.util.List;

import com.inventario.demo.Dto.EntregaDTO;
import com.inventario.demo.Dto.EntregaResumenDTO;
import com.inventario.demo.Dto.TotalEntregaDTO;

public interface IEntregaService {

	/** Registra una entrega con una o varias líneas, cada una con su destino. */
	EntregaDTO registrar(EntregaDTO dto);

	/** Historial filtrable por persona, área, producto y rango (RF21). */
	List<EntregaResumenDTO> listar(LocalDate desde, LocalDate hasta, Integer idPersona, Integer idArea,
			Integer idProducto);

	/** Cuánto se entregó de cada producto con el mismo filtro del historial. */
	List<TotalEntregaDTO> totales(LocalDate desde, LocalDate hasta, Integer idPersona, Integer idArea,
			Integer idProducto);

	/** Una entrega con sus líneas. */
	EntregaDTO detalle(Integer id);
}
