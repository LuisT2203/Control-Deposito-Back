package com.inventario.demo.interfacesService;

import java.util.List;

import com.inventario.demo.Dto.LoteDisponibleDTO;
import com.inventario.demo.modelo.LoteConSaldo;
import com.inventario.demo.modelo.Producto;

public interface ILoteService {

	/** Lotes con saldo de un producto, del que vence primero al último. */
	List<LoteDisponibleDTO> lotesConSaldo(Integer idProducto);

	/** Los mismos lotes, para que la entrega elija de dónde descuenta. */
	List<LoteConSaldo> disponibles(Producto producto);
}
