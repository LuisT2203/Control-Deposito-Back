package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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

import com.inventario.demo.Dto.AjusteDTO;
import com.inventario.demo.Dto.AjusteResultadoDTO;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.Rol;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

@ExtendWith(MockitoExtension.class)
class AjusteServiceTest {

	@Mock
	private MovimientoRepository movimientoRepository;
	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private LoteRepository loteRepository;
	@Mock
	private SaldoService saldoService;
	@Mock
	private AuditoriaService auditoria;

	private AjusteService service;

	@BeforeEach
	void setUp() {
		service = new AjusteService(movimientoRepository, productoRepository, loteRepository, saldoService,
				auditoria);
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("hermana", "x",
				List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
	}

	@AfterEach
	void limpiar() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void ajusteSinObservacionEsRechazado_rn31() {
		cuandoEsAdmin();
		when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "Papel higiénico", true)));
		AjusteDTO dto = ajuste(1, null, TipoMovimiento.AJUSTE_MAS, "2", "   ");

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.registrar(dto));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertTrue(error.getMessage().contains("observación"));
	}

	@Test
	void usuarioComunNoPuedeAjustar_rn19() {
		when(auditoria.exigirAdmin()).thenThrow(new ReglaNegocioException(
				"Esta operación es solo para la hermana", HttpStatus.FORBIDDEN));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(ajuste(1, null, TipoMovimiento.AJUSTE_MAS, "2", "Conteo")));

		assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
	}

	@Test
	void soloSeAjustaHaciaArribaOHaciaAbajo_rn31() {
		cuandoEsAdmin();
		AjusteDTO dto = ajuste(1, null, TipoMovimiento.INGRESO, "2", "Conteo");

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.registrar(dto));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
	}

	@Test
	void elAjusteQueRestaNoDejaSaldoNegativo_rn01() {
		cuandoEsAdmin();
		Producto producto = producto(1, "Papel higiénico", true);
		when(productoRepository.findById(1)).thenReturn(Optional.of(producto));
		when(loteRepository.findByProductoIdProductoOrderByFechaVencimientoAscIdLoteAsc(1))
				.thenReturn(List.of());
		when(saldoService.saldoDe(1)).thenReturn(new BigDecimal("1"));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(ajuste(1, null, TipoMovimiento.AJUSTE_MENOS, "2", "Faltante")));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
	}

	@Test
	void siElProductoTieneLotesElAjusteExigeUno() {
		cuandoEsAdmin();
		Producto producto = producto(1, "Papel higiénico", true);
		when(productoRepository.findById(1)).thenReturn(Optional.of(producto));
		when(loteRepository.findByProductoIdProductoOrderByFechaVencimientoAscIdLoteAsc(1))
				.thenReturn(List.of(lote(5, producto, "10", null)));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(ajuste(1, null, TipoMovimiento.AJUSTE_MAS, "2", "Conteo")));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertTrue(error.getMessage().contains("lote"));
	}

	@Test
	void noSeAjustaUnProductoDadoDeBaja() {
		cuandoEsAdmin();
		when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "Viejo", false)));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(ajuste(1, null, TipoMovimiento.AJUSTE_MAS, "2", "Conteo")));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
	}

	@Test
	void elAjusteConLoteUsaElCostoDelLote_rn13() {
		cuandoEsAdmin();
		Producto producto = producto(1, "Papel higiénico", true);
		Lote lote = lote(5, producto, "10", new BigDecimal("150"));
		when(productoRepository.findById(1)).thenReturn(Optional.of(producto));
		when(loteRepository.findByProductoIdProductoOrderByFechaVencimientoAscIdLoteAsc(1))
				.thenReturn(List.of(lote));
		when(saldoService.saldoDe(1)).thenReturn(new BigDecimal("10"));
		when(movimientoRepository.save(any(Movimiento.class))).thenAnswer(i -> {
			Movimiento movimiento = i.getArgument(0);
			movimiento.setIdMovimiento(9);
			return movimiento;
		});

		AjusteResultadoDTO resultado = service.registrar(
				ajuste(1, 5, TipoMovimiento.AJUSTE_MAS, "2", "Aparecieron dos paquetes"));

		assertEquals(TipoMovimiento.AJUSTE_MAS, resultado.getTipo());
		assertEquals(new BigDecimal("150"), resultado.getCostoUnitario());
		assertEquals(new BigDecimal("12"), resultado.getSaldoDespues());
		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		org.mockito.Mockito.verify(movimientoRepository).save(captor.capture());
		assertEquals(new BigDecimal("2"), captor.getValue().getCantidad());
		assertEquals("Aparecieron dos paquetes", captor.getValue().getObservacion());
	}

	@Test
	void elAjusteQueRestaNoTomaMasQueElSaldoDelLote() {
		cuandoEsAdmin();
		Producto producto = producto(1, "Papel higiénico", true);
		Lote lote = lote(5, producto, "1", new BigDecimal("150"));
		when(productoRepository.findById(1)).thenReturn(Optional.of(producto));
		when(loteRepository.findByProductoIdProductoOrderByFechaVencimientoAscIdLoteAsc(1))
				.thenReturn(List.of(lote));
		when(saldoService.saldoDe(1)).thenReturn(new BigDecimal("10"));
		when(saldoService.saldosPorLote(1)).thenReturn(Map.of(5, new BigDecimal("1")));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(ajuste(1, 5, TipoMovimiento.AJUSTE_MENOS, "2", "Faltante")));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
	}

	private void cuandoEsAdmin() {
		when(auditoria.exigirAdmin()).thenReturn(usuario());
	}

	private AjusteDTO ajuste(int idProducto, Integer idLote, TipoMovimiento tipo, String cantidad,
			String observacion) {
		AjusteDTO dto = new AjusteDTO();
		dto.setIdProducto(idProducto);
		dto.setIdLote(idLote);
		dto.setTipo(tipo);
		dto.setCantidad(new BigDecimal(cantidad));
		dto.setObservacion(observacion);
		return dto;
	}

	private Producto producto(int id, String nombre, boolean activo) {
		Producto producto = new Producto();
		producto.setIdProducto(id);
		producto.setNombre(nombre);
		producto.setActivo(activo);
		return producto;
	}

	private Lote lote(int id, Producto producto, String cantidad, BigDecimal costo) {
		Lote lote = new Lote();
		lote.setIdLote(id);
		lote.setProducto(producto);
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCostoUnitario(costo);
		lote.setFechaVencimiento(LocalDate.now().plusYears(1));
		return lote;
	}

	private Usuario usuario() {
		Rol rol = new Rol();
		rol.setNombreRol("ADMIN");
		Usuario usuario = new Usuario();
		usuario.setId(1);
		usuario.setUsuario("hermana");
		usuario.setRol(rol);
		return usuario;
	}
}
