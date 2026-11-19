package com.inventario.demo.interfacesService;

import com.inventario.demo.Dto.EntregaDTO;

public interface IEntregaService {

	/** Registra una entrega con una o varias líneas, cada una con su destino. */
	EntregaDTO registrar(EntregaDTO dto);
}
