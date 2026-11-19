package com.inventario.demo.interfacesService;

import com.inventario.demo.Dto.DevolucionDTO;
import com.inventario.demo.Dto.DevolucionResultadoDTO;

public interface IDevolucionService {

	/** Devuelve al lote de origen, con tope acumulado (RN25, D18, D35). */
	DevolucionResultadoDTO registrar(DevolucionDTO dto);
}
