package com.inventario.demo.interfacesService;

import java.util.List;

import com.inventario.demo.Dto.AreaDTO;

public interface IAreaService {

	List<AreaDTO> listar(boolean incluirInactivas);

	AreaDTO listarId(Integer id);

	AreaDTO guardar(AreaDTO dto);

	AreaDTO actualizar(AreaDTO dto);

	AreaDTO cambiarActivo(Integer id, boolean activo);
}
