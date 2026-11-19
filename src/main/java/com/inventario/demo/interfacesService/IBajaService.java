package com.inventario.demo.interfacesService;

import com.inventario.demo.Dto.BajaDTO;
import com.inventario.demo.Dto.BajaResultadoDTO;

public interface IBajaService {

	/** Descuenta stock con un motivo obligatorio (RN18, RN25). */
	BajaResultadoDTO registrar(BajaDTO dto);
}
