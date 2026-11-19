package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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

import com.inventario.demo.Dto.ResponsableDTO;
import com.inventario.demo.interfaces.AreaRepository;
import com.inventario.demo.interfaces.ResponsableRepository;
import com.inventario.demo.modelo.Responsable;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

@ExtendWith(MockitoExtension.class)
class ResponsableServiceTest {

	@Mock
	private ResponsableRepository responsableRepository;
	@Mock
	private AreaRepository areaRepository;
	@Mock
	private AuditoriaService auditoria;

	private ResponsableService service;

	@BeforeEach
	void setUp() {
		service = new ResponsableService(responsableRepository, areaRepository, auditoria);
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("hermana", "x",
				List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
	}

	@AfterEach
	void limpiar() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void elNombreDeResponsableEsUnico_rf18() {
		when(responsableRepository.existsByNombreIgnoreCase("Ana")).thenReturn(true);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.guardar(dto("Ana")));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		verify(responsableRepository, never()).save(any(Responsable.class));
	}

	@Test
	void noSeDesactivaUnResponsableConAreasActivas_rn35() {
		when(responsableRepository.findById(1)).thenReturn(Optional.of(responsable(1, "Ana", true)));
		when(areaRepository.existsByResponsableIdResponsableAndActivoTrue(1)).thenReturn(true);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.cambiarActivo(1, false));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		verify(responsableRepository, never()).save(any(Responsable.class));
	}

	@Test
	void laFichaDeResponsableGuardaQuienYCuando_rnf06() {
		when(responsableRepository.existsByNombreIgnoreCase("Ana")).thenReturn(false);
		when(auditoria.usuarioActual()).thenReturn(usuario("hermana"));
		when(responsableRepository.save(any(Responsable.class))).thenAnswer(i -> i.getArgument(0));

		ResponsableDTO creado = service.guardar(dto("Ana"));

		assertEquals("Ana", creado.getNombre());
		assertEquals("hermana", creado.getActualizadoPor());
		assertNotNull(creado.getActualizadoEn());
	}

	private ResponsableDTO dto(String nombre) {
		ResponsableDTO dto = new ResponsableDTO();
		dto.setNombre(nombre);
		return dto;
	}

	private Responsable responsable(int id, String nombre, boolean activo) {
		Responsable responsable = new Responsable();
		responsable.setIdResponsable(id);
		responsable.setNombre(nombre);
		responsable.setActivo(activo);
		return responsable;
	}

	private Usuario usuario(String nombre) {
		Usuario usuario = new Usuario();
		usuario.setUsuario(nombre);
		usuario.setClave("HASH");
		usuario.setEstado(true);
		return usuario;
	}
}
