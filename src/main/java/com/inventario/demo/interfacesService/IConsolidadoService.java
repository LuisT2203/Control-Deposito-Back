package com.inventario.demo.interfacesService;

import com.inventario.demo.Dto.ConsolidadoDTO;

public interface IConsolidadoService {

	/** Consolidado del mes `AAAA-MM`; sin mes, el actual (ECUS-13). */
	ConsolidadoDTO consolidado(String mes);
}
