package com.inventario.demo.interfacesService;

import com.inventario.demo.Dto.AjusteDTO;
import com.inventario.demo.Dto.AjusteResultadoDTO;

public interface IAjusteService {

	AjusteResultadoDTO registrar(AjusteDTO dto);
}
