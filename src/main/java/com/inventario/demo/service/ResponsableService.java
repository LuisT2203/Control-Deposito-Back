package com.inventario.demo.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.ResponsableDTO;
import com.inventario.demo.interfaces.AreaRepository;
import com.inventario.demo.interfaces.ResponsableRepository;
import com.inventario.demo.interfacesService.IResponsableService;
import com.inventario.demo.modelo.Responsable;
import com.inventario.demo.utils.ModeloNotFoundException;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Personas a cargo de las áreas. Un responsable con áreas activas no se puede
 * desactivar: el área quedaría sin responsable (RN35).
 */
@Service
public class ResponsableService implements IResponsableService {

	private static final int NOMBRE_MAXIMO = 80;

	private final ResponsableRepository responsableRepository;
	private final AreaRepository areaRepository;
	private final AuditoriaService auditoria;

	public ResponsableService(ResponsableRepository responsableRepository, AreaRepository areaRepository,
			AuditoriaService auditoria) {
		this.responsableRepository = responsableRepository;
		this.areaRepository = areaRepository;
		this.auditoria = auditoria;
	}

	@Override
	@Transactional(readOnly = true)
	public List<ResponsableDTO> listar(boolean incluirInactivos) {
		List<Responsable> responsables = incluirInactivos
				? responsableRepository.findAllByOrderByNombreAsc()
				: responsableRepository.findByActivoTrueOrderByNombreAsc();
		return responsables.stream().map(this::aDto).toList();
	}

	@Override
	@Transactional
	public ResponsableDTO guardar(ResponsableDTO dto) {
		String nombre = nombreValido(dto.getNombre());
		if (responsableRepository.existsByNombreIgnoreCase(nombre)) {
			throw new ReglaNegocioException("Ya existe un responsable con ese nombre", HttpStatus.CONFLICT);
		}
		Responsable responsable = new Responsable();
		responsable.setNombre(nombre);
		responsable.setActivo(true);
		marcarAuditoria(responsable);
		return aDto(responsableRepository.save(responsable));
	}

	@Override
	@Transactional
	public ResponsableDTO actualizar(ResponsableDTO dto) {
		if (dto.getIdResponsable() == null) {
			throw new ReglaNegocioException("El responsable es obligatorio", HttpStatus.BAD_REQUEST);
		}
		Responsable responsable = buscar(dto.getIdResponsable());
		String nombre = nombreValido(dto.getNombre());
		if (responsableRepository.existsByNombreIgnoreCaseAndIdResponsableNot(nombre, responsable.getIdResponsable())) {
			throw new ReglaNegocioException("Ya existe un responsable con ese nombre", HttpStatus.CONFLICT);
		}
		responsable.setNombre(nombre);
		marcarAuditoria(responsable);
		return aDto(responsableRepository.save(responsable));
	}

	@Override
	@Transactional
	public ResponsableDTO cambiarActivo(Integer id, boolean activo) {
		Responsable responsable = buscar(id);
		if (!activo && areaRepository.existsByResponsableIdResponsableAndActivoTrue(id)) {
			throw new ReglaNegocioException(
					"El responsable tiene áreas activas: primero reasignalas a otra persona", HttpStatus.CONFLICT);
		}
		responsable.setActivo(activo);
		marcarAuditoria(responsable);
		return aDto(responsableRepository.save(responsable));
	}

	private Responsable buscar(Integer id) {
		if (id == null) {
			throw new ReglaNegocioException("El responsable es obligatorio", HttpStatus.BAD_REQUEST);
		}
		return responsableRepository.findById(id)
				.orElseThrow(() -> new ModeloNotFoundException("Responsable no encontrado"));
	}

	private void marcarAuditoria(Responsable responsable) {
		responsable.setActualizadoEn(LocalDateTime.now());
		responsable.setActualizadoPor(auditoria.usuarioActual());
	}

	private String nombreValido(String nombre) {
		if (nombre == null || nombre.isBlank()) {
			throw new ReglaNegocioException("El nombre del responsable es obligatorio", HttpStatus.BAD_REQUEST);
		}
		String limpio = nombre.trim().replaceAll("\\s+", " ");
		if (limpio.length() > NOMBRE_MAXIMO) {
			throw new ReglaNegocioException(
					"El nombre del responsable no puede superar los " + NOMBRE_MAXIMO + " caracteres",
					HttpStatus.BAD_REQUEST);
		}
		return limpio;
	}

	private ResponsableDTO aDto(Responsable responsable) {
		ResponsableDTO dto = new ResponsableDTO();
		dto.setIdResponsable(responsable.getIdResponsable());
		dto.setNombre(responsable.getNombre());
		dto.setActivo(responsable.isActivo());
		dto.setActualizadoEn(responsable.getActualizadoEn());
		dto.setActualizadoPor(responsable.getActualizadoPor() == null ? null
				: responsable.getActualizadoPor().getUsuario());
		return dto;
	}
}
