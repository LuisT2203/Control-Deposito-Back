package com.inventario.demo.interfacesService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.inventario.demo.Dto.EntregaDTO;
import com.inventario.demo.Dto.EntregaResumenDTO;
import com.inventario.demo.Dto.TotalEntregaDTO;
import com.inventario.demo.modelo.TipoEntrega;

public interface IEntregaService {

	/** Registra una entrega de área o al personal, con una o varias líneas. */
	EntregaDTO registrar(EntregaDTO dto);

	/** Historial filtrable por tipo, persona, área, producto y rango (RF21, RF22). */
	List<EntregaResumenDTO> listar(LocalDate desde, LocalDate hasta, TipoEntrega tipo, Integer idPersona,
			Integer idArea, Integer idProducto);

	/** Cuánto se entregó de cada producto con el mismo filtro del historial. */
	List<TotalEntregaDTO> totales(LocalDate desde, LocalDate hasta, TipoEntrega tipo, Integer idPersona,
			Integer idArea, Integer idProducto);

	/** Una entrega con sus líneas. */
	EntregaDTO detalle(Integer id);

	/** Cuándo se entregó por última vez ese producto a esa área, si alguna vez. */
	LocalDateTime ultimaEntrega(Integer idArea, Integer idProducto);
}
