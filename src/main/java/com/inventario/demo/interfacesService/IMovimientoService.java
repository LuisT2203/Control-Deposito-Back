package com.inventario.demo.interfacesService;

import java.util.List;

import com.inventario.demo.Dto.MovimientoDTO;

public interface IMovimientoService {

	/** Los últimos movimientos del depósito, para el panel (RF13). */
	List<MovimientoDTO> ultimos(int limite);
}
