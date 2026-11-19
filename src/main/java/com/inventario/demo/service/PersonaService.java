package com.inventario.demo.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.PersonaDTO;
import com.inventario.demo.interfaces.AreaRepository;
import com.inventario.demo.interfaces.PersonaRepository;
import com.inventario.demo.interfacesService.IPersonaService;
import com.inventario.demo.modelo.Persona;
import com.inventario.demo.utils.ModeloNotFoundException;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Personal del colegio. Cada integrante existe por sí mismo, tenga área a cargo
 * o no (D44). Con áreas activas no se puede desactivar: el área quedaría sin
 * nadie a cargo (RN35). Tampoco se borra: se desactiva, porque sus entregas
 * tienen que seguir siendo legibles (RN36).
 */
@Service
public class PersonaService implements IPersonaService {

	private static final int NOMBRE_MAXIMO = 80;

	private final PersonaRepository personaRepository;
	private final AreaRepository areaRepository;
	private final AuditoriaService auditoria;

	public PersonaService(PersonaRepository personaRepository, AreaRepository areaRepository,
			AuditoriaService auditoria) {
		this.personaRepository = personaRepository;
		this.areaRepository = areaRepository;
		this.auditoria = auditoria;
	}

	@Override
	@Transactional(readOnly = true)
	public List<PersonaDTO> listar(boolean incluirInactivos) {
		List<Persona> personas = incluirInactivos
				? personaRepository.findAllByOrderByNombreAsc()
				: personaRepository.findByActivoTrueOrderByNombreAsc();
		return personas.stream().map(this::aDto).toList();
	}

	@Override
	@Transactional
	public PersonaDTO guardar(PersonaDTO dto) {
		String nombre = nombreValido(dto.getNombre());
		if (personaRepository.existsByNombreIgnoreCase(nombre)) {
			throw new ReglaNegocioException("Ya existe una persona con ese nombre", HttpStatus.CONFLICT);
		}
		Persona persona = new Persona();
		persona.setNombre(nombre);
		persona.setActivo(true);
		marcarAuditoria(persona);
		return aDto(personaRepository.save(persona));
	}

	@Override
	@Transactional
	public PersonaDTO actualizar(PersonaDTO dto) {
		if (dto.getIdPersona() == null) {
			throw new ReglaNegocioException("La persona es obligatoria", HttpStatus.BAD_REQUEST);
		}
		Persona persona = buscar(dto.getIdPersona());
		String nombre = nombreValido(dto.getNombre());
		if (personaRepository.existsByNombreIgnoreCaseAndIdPersonaNot(nombre, persona.getIdPersona())) {
			throw new ReglaNegocioException("Ya existe una persona con ese nombre", HttpStatus.CONFLICT);
		}
		persona.setNombre(nombre);
		marcarAuditoria(persona);
		return aDto(personaRepository.save(persona));
	}

	@Override
	@Transactional
	public PersonaDTO cambiarActivo(Integer id, boolean activo) {
		Persona persona = buscar(id);
		if (!activo && areaRepository.existsByPersonaIdPersonaAndActivoTrue(id)) {
			throw new ReglaNegocioException(
					"La persona tiene áreas activas: primero reasignalas a otra", HttpStatus.CONFLICT);
		}
		persona.setActivo(activo);
		marcarAuditoria(persona);
		return aDto(personaRepository.save(persona));
	}

	private Persona buscar(Integer id) {
		if (id == null) {
			throw new ReglaNegocioException("La persona es obligatoria", HttpStatus.BAD_REQUEST);
		}
		return personaRepository.findById(id)
				.orElseThrow(() -> new ModeloNotFoundException("Persona no encontrada"));
	}

	private void marcarAuditoria(Persona persona) {
		persona.setActualizadoEn(LocalDateTime.now());
		persona.setActualizadoPor(auditoria.usuarioActual());
	}

	private String nombreValido(String nombre) {
		if (nombre == null || nombre.isBlank()) {
			throw new ReglaNegocioException("El nombre es obligatorio", HttpStatus.BAD_REQUEST);
		}
		String limpio = nombre.trim().replaceAll("\\s+", " ");
		if (limpio.length() > NOMBRE_MAXIMO) {
			throw new ReglaNegocioException(
					"El nombre no puede superar los " + NOMBRE_MAXIMO + " caracteres", HttpStatus.BAD_REQUEST);
		}
		return limpio;
	}

	private PersonaDTO aDto(Persona persona) {
		PersonaDTO dto = new PersonaDTO();
		dto.setIdPersona(persona.getIdPersona());
		dto.setNombre(persona.getNombre());
		dto.setActivo(persona.isActivo());
		dto.setActualizadoEn(persona.getActualizadoEn());
		dto.setActualizadoPor(persona.getActualizadoPor() == null ? null
				: persona.getActualizadoPor().getUsuario());
		return dto;
	}
}
