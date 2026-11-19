package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.inventario.demo.Dto.PersonaDTO;
import com.inventario.demo.interfaces.AreaRepository;
import com.inventario.demo.interfaces.PersonaRepository;
import com.inventario.demo.modelo.Persona;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

@ExtendWith(MockitoExtension.class)
class PersonaServiceTest {

	@Mock
	private PersonaRepository personaRepository;
	@Mock
	private AreaRepository areaRepository;
	@Mock
	private AuditoriaService auditoria;

	private PersonaService service;

	@BeforeEach
	void setUp() {
		service = new PersonaService(personaRepository, areaRepository, auditoria);
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("hermana", "x",
				List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
	}

	@AfterEach
	void limpiar() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void elNombreDePersonaEsUnico_rf18() {
		when(personaRepository.existsByNombreIgnoreCase("Ana")).thenReturn(true);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.guardar(dto("Ana")));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		verify(personaRepository, never()).save(any(Persona.class));
	}

	@Test
	void noSeDesactivaUnaPersonaConAreasActivas_rn35() {
		when(personaRepository.findById(1)).thenReturn(Optional.of(persona(1, "Ana", true)));
		when(areaRepository.existsByPersonaIdPersonaAndActivoTrue(1)).thenReturn(true);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.cambiarActivo(1, false));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		verify(personaRepository, never()).save(any(Persona.class));
	}

	@Test
	void seCreaUnaPersonaQueNoTieneArea_rn36() {
		when(personaRepository.existsByNombreIgnoreCase("Consuelo")).thenReturn(false);
		when(personaRepository.save(any(Persona.class))).thenAnswer(i -> i.getArgument(0));

		PersonaDTO creada = service.guardar(dto("Consuelo"));

		assertEquals("Consuelo", creada.getNombre());
		assertTrue(creada.isActivo());
		verifyNoInteractions(areaRepository);
	}

	/**
	 * No hay borrado de personas: se desactivan. Tener entregas no lo impide,
	 * porque el historial apunta a la ficha y sigue siendo legible (RN36).
	 */
	@Test
	void seDesactivaUnaPersonaAunqueTengaEntregas_rn36() {
		when(personaRepository.findById(1)).thenReturn(Optional.of(persona(1, "Consuelo", true)));
		when(areaRepository.existsByPersonaIdPersonaAndActivoTrue(1)).thenReturn(false);
		when(personaRepository.save(any(Persona.class))).thenAnswer(i -> i.getArgument(0));

		PersonaDTO desactivada = service.cambiarActivo(1, false);

		assertEquals(false, desactivada.isActivo());
	}

	@Test
	void laFichaDePersonaGuardaQuienYCuando_rnf06() {
		when(personaRepository.existsByNombreIgnoreCase("Ana")).thenReturn(false);
		when(auditoria.usuarioActual()).thenReturn(usuario("hermana"));
		when(personaRepository.save(any(Persona.class))).thenAnswer(i -> i.getArgument(0));

		PersonaDTO creada = service.guardar(dto("Ana"));

		assertEquals("Ana", creada.getNombre());
		assertEquals("hermana", creada.getActualizadoPor());
		assertNotNull(creada.getActualizadoEn());
	}

	private PersonaDTO dto(String nombre) {
		PersonaDTO dto = new PersonaDTO();
		dto.setNombre(nombre);
		return dto;
	}

	private Persona persona(int id, String nombre, boolean activo) {
		Persona persona = new Persona();
		persona.setIdPersona(id);
		persona.setNombre(nombre);
		persona.setActivo(activo);
		return persona;
	}

	private Usuario usuario(String nombre) {
		Usuario usuario = new Usuario();
		usuario.setUsuario(nombre);
		usuario.setClave("HASH");
		usuario.setEstado(true);
		return usuario;
	}
}
