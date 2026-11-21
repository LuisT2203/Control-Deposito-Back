package com.inventario.demo.interfacesService;

import java.util.List;

import com.inventario.demo.Dto.LoteDisponibleDTO;
import com.inventario.demo.modelo.LoteConSaldo;
import com.inventario.demo.modelo.Producto;

public interface ILoteService {

	/** Lotes con saldo de un producto, del que vence primero al último. */
	List<LoteDisponibleDTO> lotesConSaldo(Integer idProducto);

	/**
	 * Con `incluirSinSaldo` trae también los agotados. El ajuste lo necesita:
	 * corregir un lote que quedó en cero es un caso real.
	 */
	List<LoteDisponibleDTO> lotesConSaldo(Integer idProducto, boolean incluirSinSaldo);

	/** Los mismos lotes, para que la entrega elija de dónde descuenta. */
	List<LoteConSaldo> disponibles(Producto producto);
}
