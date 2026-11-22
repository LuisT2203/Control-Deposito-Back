package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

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

import com.inventario.demo.Dto.ConsolidadoDTO;
import com.inventario.demo.interfaces.AreaRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.PeriodoAreaRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.modelo.Area;
import com.inventario.demo.modelo.PeriodoArea;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.Rol;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

@ExtendWith(MockitoExtension.class)
class ConsolidadoServiceTest {

	private static final List<TipoMovimiento> CONSUMO = List.of(TipoMovimiento.ENTREGA,
			TipoMovimiento.DEVOLUCION);
	private static final LocalDate DESDE = LocalDate.of(2026, 11, 1);
	private static final LocalDate HASTA = LocalDate.of(2026, 11, 30);
	private static final LocalDate DESDE_ANTERIOR = LocalDate.of(2026, 10, 1);
	private static final LocalDate HASTA_ANTERIOR = LocalDate.of(2026, 10, 31);

	@Mock
	private MovimientoRepository movimientoRepository;
	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private AreaRepository areaRepository;
	@Mock
	private PeriodoAreaRepository periodoAreaRepository;
	@Mock
	private AuditoriaService auditoria;

	private ConsolidadoService service;

	@BeforeEach
	void setUp() {
		service = new ConsolidadoService(movimientoRepository, productoRepository, areaRepository,
				periodoAreaRepository, auditoria);
		when(auditoria.exigirAdmin()).thenReturn(usuario());
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("hermana", "x",
				List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
	}

	@AfterEach
	void limpiar() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void elConsolidadoCoincideConLaSumaDeMovimientos() {
		cuandoProducto(1, "Papel higiénico");
		cuandoArea(1, "Baño 1");
		when(movimientoRepository.consolidadoPorProducto(CONSUMO, DESDE, HASTA)).thenReturn(filas(
				new Object[] { 1, TipoMovimiento.ENTREGA, new BigDecimal("5") },
				new Object[] { 1, TipoMovimiento.ENTREGA, new BigDecimal("3") },
				new Object[] { 1, TipoMovimiento.DEVOLUCION, new BigDecimal("2") }));
		when(movimientoRepository.costoEntregadoPorProducto(TipoMovimiento.ENTREGA, DESDE, HASTA))
				.thenReturn(filas(new Object[] { 1, new BigDecimal("800") }));
		when(movimientoRepository.consolidadoPorArea(CONSUMO, DESDE, HASTA)).thenReturn(filas(
				new Object[] { 1, TipoMovimiento.ENTREGA, new BigDecimal("8") },
				new Object[] { 1, TipoMovimiento.DEVOLUCION, new BigDecimal("2") }));
		when(movimientoRepository.entregasEntre(DESDE, HASTA)).thenReturn(2L);

		ConsolidadoDTO dto = service.consolidado("2026-11");

		assertEquals("2026-11", dto.getMes());
		assertEquals(new BigDecimal("8"), dto.getTotalEntregado());
		assertEquals(new BigDecimal("2"), dto.getTotalDevuelto());
		assertEquals(new BigDecimal("6"), dto.getTotalNeto());
		assertEquals(new BigDecimal("800"), dto.getTotalGasto());
		assertEquals(2, dto.getEntregas());

		assertEquals(1, dto.getProductos().size());
		assertEquals(new BigDecimal("6"), dto.getProductos().get(0).getNeto());
		assertEquals(new BigDecimal("800"), dto.getProductos().get(0).getCosto());
		assertEquals(new BigDecimal("0"), dto.getProductos().get(0).getNetoMesAnterior());
		assertEquals(new BigDecimal("6"), dto.getProductos().get(0).getVariacion());
		assertNull(dto.getProductos().get(0).getVariacionPorcentaje());

		assertEquals(1, dto.getAreas().size());
		assertEquals(new BigDecimal("6"), dto.getAreas().get(0).getCantidad());
	}

	@Test
	void comparaConElMesAnterior() {
		cuandoProducto(1, "Papel higiénico");
		cuandoArea(1, "Baño 1");
		when(movimientoRepository.consolidadoPorProducto(CONSUMO, DESDE, HASTA)).thenReturn(filas(
				new Object[] { 1, TipoMovimiento.ENTREGA, new BigDecimal("4") }));
		when(movimientoRepository.costoEntregadoPorProducto(TipoMovimiento.ENTREGA, DESDE, HASTA))
				.thenReturn(filas(new Object[] { 1, new BigDecimal("400") }));
		when(movimientoRepository.consolidadoPorProducto(CONSUMO, DESDE_ANTERIOR, HASTA_ANTERIOR))
				.thenReturn(filas(new Object[] { 1, TipoMovimiento.ENTREGA, new BigDecimal("2") }));
		when(movimientoRepository.costoEntregadoPorProducto(TipoMovimiento.ENTREGA, DESDE_ANTERIOR,
				HASTA_ANTERIOR)).thenReturn(filas(new Object[] { 1, new BigDecimal("200") }));

		ConsolidadoDTO dto = service.consolidado("2026-11");

		assertEquals(new BigDecimal("2"), dto.getProductos().get(0).getNetoMesAnterior());
		assertEquals(new BigDecimal("2"), dto.getProductos().get(0).getVariacion());
		assertEquals(0, new BigDecimal("100.0").compareTo(dto.getProductos().get(0).getVariacionPorcentaje()));
		assertEquals(new BigDecimal("2"), dto.getTotalNetoMesAnterior());
		assertEquals(new BigDecimal("200"), dto.getTotalGastoMesAnterior());
	}

	@Test
	void mesSinMovimientosInformaElVacio() {
		ConsolidadoDTO dto = service.consolidado("2026-11");

		assertTrue(dto.getProductos().isEmpty());
		assertTrue(dto.getAreas().isEmpty());
		assertEquals(BigDecimal.ZERO, dto.getTotalEntregado());
		assertEquals(BigDecimal.ZERO, dto.getTotalNeto());
		assertEquals(0, dto.getEntregas());
	}

	@Test
	void losDiasPromedioSoloCuentanPeriodosCerradosQueEmpezaronEnElMes_d48() {
		cuandoArea(1, "Baño 1");
		when(movimientoRepository.consolidadoPorArea(CONSUMO, DESDE, HASTA)).thenReturn(filas(
				new Object[] { 1, TipoMovimiento.ENTREGA, new BigDecimal("3") }));
		when(periodoAreaRepository.iniciadosEntre(DESDE, HASTA)).thenReturn(List.of(
				periodo(1, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 3)),
				periodo(2, LocalDate.of(2026, 11, 10), null)));

		ConsolidadoDTO dto = service.consolidado("2026-11");

		assertEquals(1, dto.getAreas().size());
		assertEquals(new BigDecimal("2.0"), dto.getAreas().get(0).getDiasPromedio());
		assertEquals(1, dto.getAreas().get(0).getPeriodos());
	}

	@Test
	void laDevolucionRestaDelNetoYNoDelCosto() {
		cuandoProducto(1, "Papel higiénico");
		when(movimientoRepository.consolidadoPorProducto(CONSUMO, DESDE, HASTA)).thenReturn(filas(
				new Object[] { 1, TipoMovimiento.ENTREGA, new BigDecimal("5") },
				new Object[] { 1, TipoMovimiento.DEVOLUCION, new BigDecimal("2") }));
		when(movimientoRepository.costoEntregadoPorProducto(TipoMovimiento.ENTREGA, DESDE, HASTA))
				.thenReturn(filas(new Object[] { 1, new BigDecimal("500") }));

		ConsolidadoDTO dto = service.consolidado("2026-11");

		assertEquals(new BigDecimal("3"), dto.getProductos().get(0).getNeto());
		assertEquals(new BigDecimal("500"), dto.getProductos().get(0).getCosto());
	}

	@Test
	void unProductoQueSoloSeMovioElMesAnteriorApareceEnCero() {
		cuandoProducto(2, "Escobas");
		when(movimientoRepository.consolidadoPorProducto(CONSUMO, DESDE, HASTA)).thenReturn(List.of());
		when(movimientoRepository.consolidadoPorProducto(CONSUMO, DESDE_ANTERIOR, HASTA_ANTERIOR))
				.thenReturn(filas(new Object[] { 2, TipoMovimiento.ENTREGA, new BigDecimal("2") }));

		ConsolidadoDTO dto = service.consolidado("2026-11");

		assertEquals(1, dto.getProductos().size());
		assertEquals(BigDecimal.ZERO, dto.getProductos().get(0).getNeto());
		assertEquals(new BigDecimal("2"), dto.getProductos().get(0).getNetoMesAnterior());
		assertEquals(new BigDecimal("-2"), dto.getProductos().get(0).getVariacion());
	}

	@Test
	void elMesInvalidoSeRechaza() {
		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.consolidado("2026-13"));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertTrue(error.getMessage().contains("AAAA-MM"));
	}

	private void cuandoProducto(int id, String nombre) {
		Producto producto = new Producto();
		producto.setIdProducto(id);
		producto.setNombre(nombre);
		producto.setUnidad(UnidadMedida.UND);
		when(productoRepository.findAll()).thenReturn(List.of(producto));
	}

	private void cuandoArea(int id, String nombre) {
		Area area = new Area();
		area.setIdArea(id);
		area.setNombre(nombre);
		when(areaRepository.findAll()).thenReturn(List.of(area));
	}

	private PeriodoArea periodo(int id, LocalDate inicio, LocalDate fin) {
		Area area = new Area();
		area.setIdArea(1);
		area.setNombre("Baño 1");
		PeriodoArea periodo = new PeriodoArea();
		periodo.setIdPeriodo(id);
		periodo.setArea(area);
		periodo.setFechaInicio(inicio);
		periodo.setFechaFin(fin);
		return periodo;
	}

	private List<Object[]> filas(Object[]... filas) {
		return List.of(filas);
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
