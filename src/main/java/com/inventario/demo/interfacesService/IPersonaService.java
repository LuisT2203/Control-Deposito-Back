package com.inventario.demo.interfacesService;

import java.util.List;

import com.inventario.demo.Dto.PersonaDTO;

public interface IPersonaService {

	List<PersonaDTO> listar(boolean incluirInactivos);

	PersonaDTO guardar(PersonaDTO dto);

	PersonaDTO actualizar(PersonaDTO dto);

	PersonaDTO cambiarActivo(Integer id, boolean activo);
}
