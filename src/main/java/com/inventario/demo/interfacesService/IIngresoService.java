package com.inventario.demo.interfacesService;

import com.inventario.demo.Dto.IngresoDTO;

public interface IIngresoService {

	IngresoDTO registrar(IngresoDTO dto);

	/** Una entrada con los lotes que creó (RF09, ECUS-03). */
	IngresoDTO detalle(Integer id);
}
