package com.inventario.demo.interfacesService;

import java.util.List;

import com.inventario.demo.Dto.ResponsableDTO;

public interface IResponsableService {

	List<ResponsableDTO> listar(boolean incluirInactivos);

	ResponsableDTO guardar(ResponsableDTO dto);

	ResponsableDTO actualizar(ResponsableDTO dto);

	ResponsableDTO cambiarActivo(Integer id, boolean activo);
}
