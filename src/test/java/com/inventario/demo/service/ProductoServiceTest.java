package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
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

import com.inventario.demo.Dto.ProductoDTO;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ModeloNotFoundException;
import com.inventario.demo.utils.ReglaNegocioException;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private LoteRepository loteRepository;
	@Mock
	private SaldoService saldoService;
	@Mock
	private AuditoriaService auditoria;

	private ProductoService service;

	@BeforeEach
	void setUp() {
		service = new ProductoService(productoRepository, loteRepository, saldoService, auditoria);
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("rosita", "x",
				List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
	}

	@AfterEach
	void limpiar() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void elNombreSeNormalizaAntesDeGuardar_rn14_d34() {
		when(productoRepository.existsByNombreIgnoreCase("Jabón líquido Dove 500 ml")).thenReturn(false);
		when(productoRepository.save(any(Producto.class))).thenAnswer(i -> i.getArgument(0));

		ProductoDTO creado = service.guardar(dto("  Jabón   líquido  Dove 500 ml "));

		assertEquals("Jabón líquido Dove 500 ml", creado.getNombre());
		assertTrue(creado.isActivo());
	}

	@Test
	void laFichaMarcaSiSeEntregaDeAUnoPorArea_d41() {
		when(productoRepository.existsByNombreIgnoreCase("Papel higiénico")).thenReturn(false);
		when(productoRepository.save(any(Producto.class))).thenAnswer(i -> i.getArgument(0));
		ProductoDTO dto = dto("Papel higiénico");
		dto.setUnaPorArea(true);

		ProductoDTO creado = service.guardar(dto);

		assertTrue(creado.isUnaPorArea());
	}

	@Test
	void todaFichaGuardaQuienYCuando_rnf06() {
		when(productoRepository.existsByNombreIgnoreCase("Jabón líquido Dove 500 ml")).thenReturn(false);
		when(auditoria.usuarioActual()).thenReturn(usuario("rosita"));
		when(productoRepository.save(any(Producto.class))).thenAnswer(i -> i.getArgument(0));

		ProductoDTO creado = service.guardar(dto("Jabón líquido Dove 500 ml"));

		assertEquals("rosita", creado.getActualizadoPor());
		assertNotNull(creado.getActualizadoEn());

		ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
		verify(productoRepository).save(captor.capture());
		assertEquals("rosita", captor.getValue().getActualizadoPor().getUsuario());
	}

	@Test
	void elNombreDeProductoEsUnico_rn14_d34() {
		when(productoRepository.existsByNombreIgnoreCase("Jabón líquido Dove 500 ml")).thenReturn(true);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.guardar(dto("Jabón líquido Dove 500 ml")));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		verify(productoRepository, never()).save(any(Producto.class));
	}

	@Test
	void elNombreNoPuedeQuedarVacio_rf04() {
		ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.guardar(dto("   ")));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(productoRepository, never()).save(any(Producto.class));
	}

	@Test
	void elNombreNoSuperaLosCienCaracteres_rf04() {
		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.guardar(dto("x".repeat(101))));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
	}

	@Test
	void elListadoTraeLosLotesConSaldo_rn23() {
		Producto papel = producto(1, "Papel higiénico", true);
		Lote conSaldo = new Lote();
		conSaldo.setIdLote(5);
		conSaldo.setProducto(papel);
		conSaldo.setFechaVencimiento(LocalDate.of(2027, 5, 31));
		Lote agotado = new Lote();
		agotado.setIdLote(6);
		agotado.setProducto(papel);
		when(productoRepository.findByActivoTrueOrderByNombreAsc()).thenReturn(List.of(papel));
		when(saldoService.saldos()).thenReturn(Map.of(1, new BigDecimal("10")));
		when(saldoService.saldosPorLote()).thenReturn(Map.of(5, new BigDecimal("10"), 6, BigDecimal.ZERO));
		when(loteRepository.findAll()).thenReturn(List.of(conSaldo, agotado));

		List<ProductoDTO> lista = service.listar(false);

		assertEquals(1, lista.get(0).getLotes().size());
		assertEquals(5, lista.get(0).getLotes().get(0).getIdLote());
		assertEquals(new BigDecimal("10"), lista.get(0).getLotes().get(0).getCantidad());
	}

	@Test
	void elCatalogoListaSoloActivos_rf05() {
		when(productoRepository.findByActivoTrueOrderByNombreAsc())
				.thenReturn(List.of(producto(1, "Papel higiénico", true), producto(2, "Jabón", true)));
		when(saldoService.saldos()).thenReturn(Map.of(1, new BigDecimal("12"), 2, new BigDecimal("3")));

		List<ProductoDTO> lista = service.listar(false);

		assertEquals(2, lista.size());
		assertEquals("Jabón", lista.get(1).getNombre());
		assertEquals(new BigDecimal("12"), lista.get(0).getStock());
		assertEquals(new BigDecimal("3"), lista.get(1).getStock());
		verify(productoRepository, never()).findAllByOrderByNombreAsc();
	}

	@Test
	void noSePuedeRepetirElNombreDeOtroProducto_d34() {
		when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "Papel higiénico", true)));
		when(productoRepository.existsByNombreIgnoreCaseAndIdProductoNot("Jabón", 1)).thenReturn(true);

		ProductoDTO cambio = dto("Jabón");
		cambio.setIdProducto(1);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.actualizar(cambio));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
	}

	@Test
	void sePuedeCorregirElNombre_rn11() {
		when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "Papel higienico", true)));
		when(productoRepository.existsByNombreIgnoreCaseAndIdProductoNot("Papel higiénico", 1)).thenReturn(false);
		when(productoRepository.save(any(Producto.class))).thenAnswer(i -> i.getArgument(0));

		ProductoDTO cambio = dto("Papel higiénico");
		cambio.setIdProducto(1);

		ProductoDTO guardado = service.actualizar(cambio);

		assertEquals("Papel higiénico", guardado.getNombre());
	}

	@Test
	void darDeBajaNoBorraLaFicha_rn11() {
		when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "Papel higiénico", true)));
		when(productoRepository.save(any(Producto.class))).thenAnswer(i -> i.getArgument(0));

		ProductoDTO guardado = service.cambiarActivo(1, false);

		assertFalse(guardado.isActivo());
		verify(productoRepository, never()).delete(any(Producto.class));
	}

	@Test
	void productoInexistenteDevuelveNoEncontrado_rf04() {
		when(productoRepository.findById(99)).thenReturn(Optional.empty());

		ModeloNotFoundException error = assertThrows(ModeloNotFoundException.class, () -> service.listarId(99));

		assertEquals("Producto no encontrado", error.getMessage());
	}

	private ProductoDTO dto(String nombre) {
		ProductoDTO dto = new ProductoDTO();
		dto.setNombre(nombre);
		dto.setUnidad(UnidadMedida.UND);
		dto.setStockMinimo(BigDecimal.ONE);
		return dto;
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
