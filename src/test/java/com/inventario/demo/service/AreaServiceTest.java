package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.inventario.demo.Dto.AreaDTO;
import com.inventario.demo.interfaces.AreaProductoRepository;
import com.inventario.demo.interfaces.AreaRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfaces.ResponsableRepository;
import com.inventario.demo.modelo.Area;
import com.inventario.demo.modelo.AreaProducto;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.Responsable;
import com.inventario.demo.modelo.TipoArea;
import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

@ExtendWith(MockitoExtension.class)
class AreaServiceTest {

	@Mock
	private AreaRepository areaRepository;
	@Mock
	private AreaProductoRepository areaProductoRepository;
	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private ResponsableRepository responsableRepository;
	@Mock
	private AuditoriaService auditoria;

	private AreaService service;

	@BeforeEach
	void setUp() {
		service = new AreaService(areaRepository, areaProductoRepository, productoRepository,
				responsableRepository, auditoria);
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("hermana", "x",
				List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
	}

	@AfterEach
	void limpiar() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void elNombreDeAreaEsUnico_rf18() {
		when(areaRepository.existsByNombreIgnoreCase("Baño 1")).thenReturn(true);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.guardar(dto("Baño 1", null, 1, List.of())));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		verify(areaRepository, never()).save(any(Area.class));
	}

	@Test
	void elNumeroDeAreaEsUnico_rf18() {
		when(areaRepository.existsByNombreIgnoreCase("Baño 1")).thenReturn(false);
		when(areaRepository.existsByNumero("1")).thenReturn(true);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.guardar(dto("Baño 1", "1", 1, List.of())));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		verify(areaRepository, never()).save(any(Area.class));
	}

	@Test
	void areaExigeResponsableActivo_rn35() {
		when(areaRepository.existsByNombreIgnoreCase("Baño 1")).thenReturn(false);
		when(responsableRepository.findById(1)).thenReturn(Optional.of(responsable(1, "Ana", false)));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.guardar(dto("Baño 1", null, 1, List.of())));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		verify(areaRepository, never()).save(any(Area.class));
	}

	@Test
	void noSeHabilitaUnProductoDadoDeBaja_rn33() {
		when(areaRepository.existsByNombreIgnoreCase("Baño 1")).thenReturn(false);
		when(responsableRepository.findById(1)).thenReturn(Optional.of(responsable(1, "Ana", true)));
		when(areaRepository.save(any(Area.class))).thenAnswer(i -> conId(i.getArgument(0), 1));
		when(productoRepository.findAllById(List.of(1))).thenReturn(List.of(producto(1, "Jabón", false)));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.guardar(dto("Baño 1", null, 1, List.of(1))));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		verify(areaProductoRepository, never()).saveAll(anyList());
	}

	@Test
	void seGuardanSoloLosProductosHabilitados_rn33() {
		when(areaRepository.existsByNombreIgnoreCase("Baño 1")).thenReturn(false);
		when(responsableRepository.findById(1)).thenReturn(Optional.of(responsable(1, "Ana", true)));
		when(areaRepository.save(any(Area.class))).thenAnswer(i -> conId(i.getArgument(0), 1));
		when(productoRepository.findAllById(List.of(1, 2)))
				.thenReturn(List.of(producto(1, "Jabón", true), producto(2, "Papel toalla", true)));

		AreaDTO creada = service.guardar(dto("Baño 1", "1", 1, List.of(1, 2)));

		assertEquals(List.of(1, 2), creada.getIdsProductos());
		verify(areaProductoRepository).borrarHabilitaciones(1);

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<AreaProducto>> captor = ArgumentCaptor.forClass(List.class);
		verify(areaProductoRepository).saveAll(captor.capture());
		assertEquals(2, captor.getValue().size());
	}

	@Test
	void actualizarSinProductosConservaLasHabilitaciones_rf18() {
		Area area = area(1, "Baño 1", true);
		when(areaRepository.findById(1)).thenReturn(Optional.of(area));
		when(areaRepository.existsByNombreIgnoreCaseAndIdAreaNot("Baño 1", 1)).thenReturn(false);
		when(responsableRepository.findById(1)).thenReturn(Optional.of(responsable(1, "Ana", true)));
		when(areaRepository.save(any(Area.class))).thenAnswer(i -> i.getArgument(0));
		when(areaProductoRepository.porArea(List.of(1)))
				.thenReturn(List.of(habilitacion(area, producto(2, "Papel toalla", true))));

		AreaDTO cambio = dto("Baño 1", null, 1, null);
		cambio.setIdArea(1);

		AreaDTO guardada = service.actualizar(cambio);

		assertEquals(List.of(2), guardada.getIdsProductos());
		verify(areaProductoRepository, never()).borrarHabilitaciones(1);
	}

	@Test
	void unAreaSeDesactivaSinBorrarla_rf18() {
		Area area = area(1, "Baño 1", true);
		when(areaRepository.findById(1)).thenReturn(Optional.of(area));
		when(areaRepository.save(any(Area.class))).thenAnswer(i -> i.getArgument(0));
		when(areaProductoRepository.porArea(List.of(1))).thenReturn(List.of());

		AreaDTO guardada = service.cambiarActivo(1, false);

		assertFalse(guardada.isActivo());
		verify(areaRepository, never()).delete(any(Area.class));
	}

	@Test
	void laFichaDeAreaGuardaQuienYCuando_rnf06() {
		when(areaRepository.existsByNombreIgnoreCase("Baño 1")).thenReturn(false);
		when(responsableRepository.findById(1)).thenReturn(Optional.of(responsable(1, "Ana", true)));
		when(auditoria.usuarioActual()).thenReturn(usuario("hermana"));
		when(areaRepository.save(any(Area.class))).thenAnswer(i -> conId(i.getArgument(0), 1));

		AreaDTO creada = service.guardar(dto("Baño 1", null, 1, List.of()));

		assertEquals("hermana", creada.getActualizadoPor());
		assertNotNull(creada.getActualizadoEn());
	}

	private AreaDTO dto(String nombre, String numero, Integer idResponsable, List<Integer> idsProductos) {
		AreaDTO dto = new AreaDTO();
		dto.setNombre(nombre);
		dto.setTipo(TipoArea.BANO);
		dto.setNumero(numero);
		dto.setIdResponsable(idResponsable);
		dto.setIdsProductos(idsProductos);
		return dto;
	}

	private Area area(int id, String nombre, boolean activo) {
		Area area = new Area();
		area.setIdArea(id);
		area.setNombre(nombre);
		area.setTipo(TipoArea.BANO);
		area.setResponsable(responsable(1, "Ana", true));
		area.setActivo(activo);
		return area;
	}

	private Area conId(Area area, int id) {
		area.setIdArea(id);
		return area;
	}

	private AreaProducto habilitacion(Area area, Producto producto) {
		AreaProducto fila = new AreaProducto();
		fila.setArea(area);
		fila.setProducto(producto);
		return fila;
	}

	private Responsable responsable(int id, String nombre, boolean activo) {
		Responsable responsable = new Responsable();
		responsable.setIdResponsable(id);
		responsable.setNombre(nombre);
		responsable.setActivo(activo);
		return responsable;
	}

	private Producto producto(int id, String nombre, boolean activo) {
		Producto producto = new Producto();
		producto.setIdProducto(id);
		producto.setNombre(nombre);
		producto.setUnidad(UnidadMedida.UND);
		producto.setStockMinimo(BigDecimal.ONE);
		producto.setActivo(activo);
		return producto;
	}

	private Usuario usuario(String nombre) {
		Usuario usuario = new Usuario();
		usuario.setUsuario(nombre);
		usuario.setClave("HASH");
		usuario.setEstado(true);
		return usuario;
	}
}
