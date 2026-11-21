package com.inventario.demo.interfacesService;

import java.util.List;

import com.inventario.demo.Dto.CierrePeriodoDTO;
import com.inventario.demo.Dto.PeriodoDTO;

public interface IPeriodoService {

	/** Períodos con sus días y sus cantidades (RN27). */
	List<PeriodoDTO> listar(Integer idArea, Integer idProducto);

	/** Cierre administrativo con motivo (RN34). */
	PeriodoDTO cerrar(Integer id, CierrePeriodoDTO dto);
}
