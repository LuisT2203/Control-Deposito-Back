package com.inventario.demo.interfacesService;

import java.time.LocalDate;
import java.util.List;

import com.inventario.demo.Dto.MovimientoDTO;

public interface IKardexService {

	List<MovimientoDTO> kardex(Integer idProducto, LocalDate desde, LocalDate hasta);
}
