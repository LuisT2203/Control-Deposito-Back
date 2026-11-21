package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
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

import com.inventario.demo.Dto.CierrePeriodoDTO;
import com.inventario.demo.Dto.PeriodoDTO;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.PeriodoAreaRepository;
import com.inventario.demo.modelo.Area;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.PeriodoArea;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.Rol;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

@ExtendWith(MockitoExtension.class)
class PeriodoServiceTest {

	@Mock
	private PeriodoAreaRepository periodoAreaRepository;
	@Mock
	private MovimientoRepository movimientoRepository;
	@Mock
	private AuditoriaService auditoria;

	private PeriodoService service;

	@BeforeEach
	void setUp() {
		service = new PeriodoService(periodoAreaRepository, movimientoRepository, auditoria);
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("hermana", "x",
				List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
	}

	@AfterEach
	void limpiar() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void nueveAlOnceSonDosDias_d22() {
		PeriodoArea periodo = periodo(1, LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 11), null);
		when(periodoAreaRepository.buscar(1, 1)).thenReturn(List.of(periodo));
		cuandoMovimientos(List.of());

		PeriodoDTO dto = service.listar(1, 1).get(0);

		assertEquals(2L, dto.getDias());
		assertFalse(dto.isAbierto());
	}

	@Test
	void elPeriodoAbiertoNoTieneDiasYSeMarcaEnCurso() {
		PeriodoArea periodo = periodo(1, LocalDate.of(2026, 11, 9), null, null);
		when(periodoAreaRepository.buscar(1, 1)).thenReturn(List.of(periodo));
		cuandoMovimientos(List.of());

		PeriodoDTO dto = service.listar(1, 1).get(0);

		assertTrue(dto.isAbierto());
		assertNull(dto.getDias());
	}

	@Test
	void elCierreAutomaticoNoCuentaLaEntregaQueAbreElSiguiente() {
		PeriodoArea periodo = periodo(1, LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 11), null);
		when(periodoAreaRepository.buscar(1, 1)).thenReturn(List.of(periodo));
		cuandoMovimientos(List.of(
				movimiento(TipoMovimiento.ENTREGA, "1", LocalDate.of(2026, 11, 9)),
				movimiento(TipoMovimiento.DEVOLUCION, "1", LocalDate.of(2026, 11, 10)),
				movimiento(TipoMovimiento.ENTREGA, "1", LocalDate.of(2026, 11, 11))));

		PeriodoDTO dto = service.listar(1, 1).get(0);

		assertEquals(new BigDecimal("1"), dto.getCantidadEntregada());
		assertEquals(new BigDecimal("1"), dto.getCantidadDevuelta());
		assertEquals(1, dto.getEntregas());
	}

	@Test
	void elCierreAdministrativoIncluyeElDiaDelCierre() {
		PeriodoArea periodo = periodo(1, LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 11),
				"Baño clausurado");
		when(periodoAreaRepository.buscar(1, 1)).thenReturn(List.of(periodo));
		cuandoMovimientos(List.of(movimiento(TipoMovimiento.ENTREGA, "2", LocalDate.of(2026, 11, 11))));

		PeriodoDTO dto = service.listar(1, 1).get(0);

		assertEquals(new BigDecimal("2"), dto.getCantidadEntregada());
		assertEquals("Baño clausurado", dto.getMotivoCierre());
	}

	@Test
	void elPeriodoDeCeroDiasCuentaSuEntrega() {
		LocalDate hoy = LocalDate.of(2026, 11, 21);
		PeriodoArea primero = periodo(1, hoy, hoy, null);
		PeriodoArea segundo = periodo(2, hoy, null, null);
		when(periodoAreaRepository.buscar(1, 1)).thenReturn(List.of(primero, segundo));
		cuandoMovimientos(List.of(
				movimiento(TipoMovimiento.ENTREGA, "1", hoy),
				movimiento(TipoMovimiento.ENTREGA, "1", hoy)));

		List<PeriodoDTO> periodos = service.listar(1, 1);

		assertEquals(new BigDecimal("1"), periodos.get(0).getCantidadEntregada());
		assertEquals(new BigDecimal("1"), periodos.get(1).getCantidadEntregada());
		assertEquals(1, periodos.get(0).getEntregas());
		assertEquals(1, periodos.get(1).getEntregas());
	}

	@Test
	void cierreAdministrativoExigeMotivo_rn34() {
		cuandoEsAdmin();

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.cerrar(1, cierre("  ")));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertTrue(error.getMessage().contains("motivo"));
		verify(periodoAreaRepository, never()).save(any(PeriodoArea.class));
	}

	@Test
	void usuarioComunNoPuedeCerrarPeriodo_rn34() {
		when(auditoria.exigirAdmin()).thenThrow(new ReglaNegocioException("Solo la hermana", HttpStatus.FORBIDDEN));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.cerrar(1, cierre("Fin de año")));

		assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
	}

	@Test
	void cerrarUnPeriodoYaCerradoSeRechaza() {
		cuandoEsAdmin();
		PeriodoArea cerrado = periodo(1, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 3), "Fin de año");
		when(periodoAreaRepository.findById(1)).thenReturn(Optional.of(cerrado));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.cerrar(1, cierre("Otro motivo")));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
	}

	@Test
	void elCierreGuardaElMotivoElUsuarioYLaFechaDeHoy() {
		Usuario hermana = cuandoEsAdmin();
		PeriodoArea abierto = periodo(1, LocalDate.now().minusDays(3), null, null);
		when(periodoAreaRepository.findById(1)).thenReturn(Optional.of(abierto));
		when(periodoAreaRepository.save(any(PeriodoArea.class))).thenAnswer(i -> i.getArgument(0));
		when(periodoAreaRepository.buscar(1, 1)).thenReturn(List.of(abierto));
		cuandoMovimientos(List.of());

		PeriodoDTO dto = service.cerrar(1, cierre("Se retiró el producto"));

		assertEquals(LocalDate.now(), dto.getFechaFin());
		assertEquals("Se retiró el producto", dto.getMotivoCierre());
		assertEquals("hermana", dto.getUsuarioCierre());
		assertFalse(dto.isAbierto());
		ArgumentCaptor<PeriodoArea> captor = ArgumentCaptor.forClass(PeriodoArea.class);
		verify(periodoAreaRepository).save(captor.capture());
		assertEquals(hermana, captor.getValue().getUsuarioCierre());
		assertEquals(hermana, captor.getValue().getActualizadoPor());
		assertEquals(LocalDate.now(), captor.getValue().getFechaFin());
	}

	private Usuario cuandoEsAdmin() {
		Usuario usuario = usuario();
		when(auditoria.exigirAdmin()).thenReturn(usuario);
		return usuario;
	}

	private void cuandoMovimientos(List<Movimiento> movimientos) {
		when(movimientoRepository.movimientosDeAreaYProducto(any(), any(), any())).thenReturn(movimientos);
	}

	private CierrePeriodoDTO cierre(String motivo) {
		CierrePeriodoDTO dto = new CierrePeriodoDTO();
		dto.setMotivo(motivo);
		return dto;
	}

	private PeriodoArea periodo(int id, LocalDate inicio, LocalDate fin, String motivo) {
		Area area = new Area();
		area.setIdArea(1);
		area.setNombre("Baño 1");
		Producto producto = new Producto();
		producto.setIdProducto(1);
		producto.setNombre("Papel higiénico");
		producto.setUnidad(UnidadMedida.UND);
		PeriodoArea periodo = new PeriodoArea();
		periodo.setIdPeriodo(id);
		periodo.setArea(area);
		periodo.setProducto(producto);
		periodo.setFechaInicio(inicio);
		periodo.setFechaFin(fin);
		periodo.setMotivoCierre(motivo);
		if (motivo != null) {
			periodo.setUsuarioCierre(usuario());
		}
		return periodo;
	}

	private Movimiento movimiento(TipoMovimiento tipo, String cantidad, LocalDate fecha) {
		Area area = new Area();
		area.setIdArea(1);
		area.setNombre("Baño 1");
		Producto producto = new Producto();
		producto.setIdProducto(1);
		producto.setNombre("Papel higiénico");
		producto.setUnidad(UnidadMedida.UND);
		Movimiento movimiento = new Movimiento();
		movimiento.setTipo(tipo);
		movimiento.setCantidad(new BigDecimal(cantidad));
		movimiento.setFecha(fecha);
		movimiento.setArea(area);
		movimiento.setProducto(producto);
		return movimiento;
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
