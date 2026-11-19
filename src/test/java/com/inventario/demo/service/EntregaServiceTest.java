package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.inventario.demo.Dto.EntregaDTO;
import com.inventario.demo.Dto.LineaEntregaDTO;
import com.inventario.demo.interfaces.AreaProductoRepository;
import com.inventario.demo.interfaces.AreaRepository;
import com.inventario.demo.interfaces.EntregaRepository;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.PeriodoAreaRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.ILoteService;
import com.inventario.demo.modelo.Area;
import com.inventario.demo.modelo.Entrega;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.LoteConSaldo;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.PeriodoArea;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

@ExtendWith(MockitoExtension.class)
class EntregaServiceTest {

	@Mock
	private EntregaRepository entregaRepository;
	@Mock
	private MovimientoRepository movimientoRepository;
	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private LoteRepository loteRepository;
	@Mock
	private AreaRepository areaRepository;
	@Mock
	private AreaProductoRepository areaProductoRepository;
	@Mock
	private PeriodoAreaRepository periodoAreaRepository;
	@Mock
	private ILoteService loteService;
	@Mock
	private AuditoriaService auditoria;

	private EntregaService service;
	private final AtomicInteger movimientos = new AtomicInteger();

	@BeforeEach
	void setUp() {
		service = new EntregaService(entregaRepository, movimientoRepository, productoRepository, loteRepository,
				areaRepository, areaProductoRepository, periodoAreaRepository, loteService, auditoria);
		when(auditoria.usuarioActual()).thenReturn(usuario("mary"));
		movimientos.set(0);
	}

	@Test
	void variasLineasConDistintosDestinosSonUnaSolaEntrega_d42() {
		Producto papel = producto(1, "Papel higiénico", true, true);
		Producto toalla = producto(2, "Papel toalla", true, true);
		when(productoRepository.findById(1)).thenReturn(Optional.of(papel));
		when(productoRepository.findById(2)).thenReturn(Optional.of(toalla));
		Lote lotePapel = lote(10, papel, "150", null);
		Lote loteToalla = lote(20, toalla, "300", null);
		when(loteService.disponibles(papel)).thenReturn(List.of(disponible(lotePapel, "40")));
		when(loteService.disponibles(toalla)).thenReturn(List.of(disponible(loteToalla, "40")));
		when(areaRepository.findById(1)).thenReturn(Optional.of(area(1, "Baño 1")));
		when(areaRepository.findById(2)).thenReturn(Optional.of(area(2, "Baño 2")));
		when(areaProductoRepository.existsByAreaIdAreaAndProductoIdProducto(anyInt(), anyInt())).thenReturn(true);
		prepararGuardado();

		EntregaDTO respuesta = service.registrar(entrega(
				linea(1, 10, 1, "1"),
				linea(1, 10, 2, "1"),
				linea(2, 20, 1, "1"),
				linea(2, 20, 2, "1")));

		verify(entregaRepository).save(any(Entrega.class));
		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository, times(4)).save(captor.capture());
		List<Movimiento> guardados = captor.getAllValues();
		assertEquals(4, respuesta.getMovimientos().size());
		assertTrue(guardados.stream().allMatch(m -> m.getEntrega().getIdEntrega() == 1));
		assertEquals(TipoMovimiento.ENTREGA, guardados.get(0).getTipo());
		assertEquals(List.of(1, 2, 1, 2), guardados.stream().map(m -> m.getArea().getIdArea()).toList());
		verify(periodoAreaRepository, times(4)).save(any(PeriodoArea.class));
		verify(periodoAreaRepository, never()).saveAndFlush(any(PeriodoArea.class));
	}

	@Test
	void laEntregaCierraYReabreElPeriodo_rn09() {
		Producto papel = producto(1, "Papel higiénico", true, true);
		when(productoRepository.findById(1)).thenReturn(Optional.of(papel));
		when(loteService.disponibles(papel)).thenReturn(List.of(disponible(lote(10, papel, "150", null), "40")));
		when(areaRepository.findById(1)).thenReturn(Optional.of(area(1, "Baño 1")));
		when(areaProductoRepository.existsByAreaIdAreaAndProductoIdProducto(1, 1)).thenReturn(true);
		PeriodoArea abierto = new PeriodoArea();
		abierto.setIdPeriodo(7);
		abierto.setFechaInicio(LocalDate.of(2026, 11, 1));
		when(periodoAreaRepository.findByAreaIdAreaAndProductoIdProductoAndFechaFinIsNull(1, 1))
				.thenReturn(Optional.of(abierto));
		prepararGuardado();

		service.registrar(entrega(linea(1, null, 1, "1")));

		ArgumentCaptor<PeriodoArea> cerrado = ArgumentCaptor.forClass(PeriodoArea.class);
		verify(periodoAreaRepository).saveAndFlush(cerrado.capture());
		assertEquals(LocalDate.now(), cerrado.getValue().getFechaFin());
		assertEquals("mary", cerrado.getValue().getActualizadoPor().getUsuario());

		ArgumentCaptor<PeriodoArea> nuevo = ArgumentCaptor.forClass(PeriodoArea.class);
		verify(periodoAreaRepository).save(nuevo.capture());
		assertEquals(LocalDate.now(), nuevo.getValue().getFechaInicio());
		assertNull(nuevo.getValue().getFechaFin());
		assertNull(nuevo.getValue().getMotivoCierre());
	}

	@Test
	void laLineaSinAreaNoAbrePeriodo_rn04() {
		Producto jabon = producto(3, "Jabón líquido", true, true);
		when(productoRepository.findById(3)).thenReturn(Optional.of(jabon));
		when(loteService.disponibles(jabon)).thenReturn(List.of(disponible(lote(11, jabon, "800", null), "9")));
		prepararGuardado();

		service.registrar(entrega(linea(3, null, null, "1")));

		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(captor.capture());
		assertNull(captor.getValue().getArea());
		verify(periodoAreaRepository, never()).save(any(PeriodoArea.class));
		verify(periodoAreaRepository, never()).saveAndFlush(any(PeriodoArea.class));
	}

	@Test
	void elReceptorEsObligatorio_rn03() {
		EntregaDTO dto = entrega(linea(1, null, 1, "1"));
		dto.setReceptor("   ");

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.registrar(dto));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(entregaRepository, never()).save(any(Entrega.class));
	}

	@Test
	void laEntregaNecesitaAlMenosUnaLinea() {
		EntregaDTO dto = new EntregaDTO();
		dto.setReceptor("Consuelo");
		dto.setLineas(List.of());

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.registrar(dto));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(entregaRepository, never()).save(any(Entrega.class));
	}

	@Test
	void rechazaProductoNoHabilitadoEnElArea_rn08() {
		Producto papel = producto(1, "Papel higiénico", true, true);
		when(productoRepository.findById(1)).thenReturn(Optional.of(papel));
		when(areaRepository.findById(1)).thenReturn(Optional.of(area(1, "Baño 1")));
		when(areaProductoRepository.existsByAreaIdAreaAndProductoIdProducto(1, 1)).thenReturn(false);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(entrega(linea(1, null, 1, "1"))));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertTrue(error.getMessage().contains("no se controla"));
	}

	@Test
	void rechazaCantidadMayorA1EnUnArea_rn10() {
		Producto papel = producto(1, "Papel higiénico", true, true);
		when(productoRepository.findById(1)).thenReturn(Optional.of(papel));
		when(areaRepository.findById(1)).thenReturn(Optional.of(area(1, "Baño 1")));
		when(areaProductoRepository.existsByAreaIdAreaAndProductoIdProducto(1, 1)).thenReturn(true);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(entrega(linea(1, null, 1, "2"))));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(entregaRepository, never()).save(any(Entrega.class));
	}

	@Test
	void laCantidadMayorAUnoSePermiteSinArea() {
		Producto jabon = producto(3, "Jabón líquido", true, true);
		when(productoRepository.findById(3)).thenReturn(Optional.of(jabon));
		when(loteService.disponibles(jabon)).thenReturn(List.of(disponible(lote(11, jabon, "800", null), "9")));
		prepararGuardado();

		service.registrar(entrega(linea(3, null, null, "3")));

		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(captor.capture());
		assertEquals(new BigDecimal("3"), captor.getValue().getCantidad());
	}

	@Test
	void noPermiteSalidaMayorAlSaldo_rn02() {
		Producto detergente = producto(4, "Detergente", true, false);
		when(productoRepository.findById(4)).thenReturn(Optional.of(detergente));
		when(loteService.disponibles(detergente))
				.thenReturn(List.of(disponible(lote(12, detergente, "2500", null), "5")));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(entrega(linea(4, null, null, "10"))));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		verify(entregaRepository, never()).save(any(Entrega.class));
	}

	@Test
	void sumaLasLineasQueCompartenLoteAntesDeValidar_rn02() {
		Producto detergente = producto(4, "Detergente", true, false);
		when(productoRepository.findById(4)).thenReturn(Optional.of(detergente));
		when(loteService.disponibles(detergente))
				.thenReturn(List.of(disponible(lote(12, detergente, "2500", null), "10")));
		when(areaRepository.findById(1)).thenReturn(Optional.of(area(1, "Cocina")));
		when(areaRepository.findById(2)).thenReturn(Optional.of(area(2, "Enfermería")));
		when(areaProductoRepository.existsByAreaIdAreaAndProductoIdProducto(anyInt(), anyInt())).thenReturn(true);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(entrega(linea(4, 12, 1, "6"), linea(4, 12, 2, "6"))));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		assertTrue(error.getMessage().contains("4 disponible"));
		verify(entregaRepository, never()).save(any(Entrega.class));
	}

	@Test
	void elCostoDeSalidaEsElDelLote_rn13() {
		Producto papel = producto(1, "Papel higiénico", true, true);
		when(productoRepository.findById(1)).thenReturn(Optional.of(papel));
		when(loteService.disponibles(papel))
				.thenReturn(List.of(disponible(lote(10, papel, "150", null), "40")));
		prepararGuardado();

		service.registrar(entrega(linea(1, null, null, "1")));

		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(captor.capture());
		assertEquals(new BigDecimal("150"), captor.getValue().getCostoUnitario());
	}

	@Test
	void sugiereElLoteQueVencePrimero_rn23() {
		Producto jabon = producto(3, "Jabón líquido", true, true);
		when(productoRepository.findById(3)).thenReturn(Optional.of(jabon));
		Lote viejo = lote(11, jabon, "800", LocalDate.now().plusMonths(1));
		Lote nuevo = lote(12, jabon, "850", LocalDate.now().plusMonths(6));
		when(loteService.disponibles(jabon))
				.thenReturn(List.of(disponible(viejo, "4"), disponible(nuevo, "4")));
		prepararGuardado();

		service.registrar(entrega(linea(3, null, null, "1")));

		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(captor.capture());
		assertEquals(11, captor.getValue().getLote().getIdLote());
	}

	@Test
	void saltaElLoteQueNoAlcanzaYSigueConElSiguiente() {
		Producto jabon = producto(3, "Jabón líquido", true, true);
		when(productoRepository.findById(3)).thenReturn(Optional.of(jabon));
		Lote casiAgotado = lote(11, jabon, "800", LocalDate.now().plusMonths(1));
		Lote completo = lote(12, jabon, "850", LocalDate.now().plusMonths(6));
		when(loteService.disponibles(jabon))
				.thenReturn(List.of(disponible(casiAgotado, "0.5"), disponible(completo, "4")));
		prepararGuardado();

		service.registrar(entrega(linea(3, null, null, "1")));

		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(captor.capture());
		assertEquals(12, captor.getValue().getLote().getIdLote());
	}

	@Test
	void guardaQuienEntrego_rn24() {
		Producto papel = producto(1, "Papel higiénico", true, true);
		when(productoRepository.findById(1)).thenReturn(Optional.of(papel));
		when(loteService.disponibles(papel)).thenReturn(List.of(disponible(lote(10, papel, "150", null), "40")));
		prepararGuardado();

		EntregaDTO respuesta = service.registrar(entrega(linea(1, null, null, "1")));

		assertEquals("mary", respuesta.getUsuario());
		ArgumentCaptor<Entrega> captor = ArgumentCaptor.forClass(Entrega.class);
		verify(entregaRepository).save(captor.capture());
		assertEquals("mary", captor.getValue().getUsuario().getUsuario());
		assertEquals(LocalDate.now(), captor.getValue().getFecha());
	}

	@Test
	void rechazaLoteDeOtroProducto() {
		Producto papel = producto(1, "Papel higiénico", true, true);
		Producto toalla = producto(2, "Papel toalla", true, true);
		when(productoRepository.findById(1)).thenReturn(Optional.of(papel));
		when(loteService.disponibles(papel)).thenReturn(List.of());
		when(loteRepository.findById(99)).thenReturn(Optional.of(lote(99, toalla, "300", null)));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(entrega(linea(1, 99, null, "1"))));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertTrue(error.getMessage().contains("no es de"));
	}

	@Test
	void rechazaUnLoteVencido() {
		Producto jabon = producto(3, "Jabón líquido", true, true);
		when(productoRepository.findById(3)).thenReturn(Optional.of(jabon));
		Lote vencido = lote(11, jabon, "800", LocalDate.now().minusDays(1));
		when(loteService.disponibles(jabon)).thenReturn(List.of(disponible(vencido, "4")));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(entrega(linea(3, null, null, "1"))));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertTrue(error.getMessage().contains("vencido"));
	}

	@Test
	void noPermiteDosLineasDelMismoProductoYArea() {
		Producto papel = producto(1, "Papel higiénico", true, true);
		when(productoRepository.findById(1)).thenReturn(Optional.of(papel));
		when(loteService.disponibles(papel)).thenReturn(List.of(disponible(lote(10, papel, "150", null), "40")));
		when(areaRepository.findById(1)).thenReturn(Optional.of(area(1, "Baño 1")));
		when(areaProductoRepository.existsByAreaIdAreaAndProductoIdProducto(1, 1)).thenReturn(true);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(entrega(linea(1, null, 1, "1"), linea(1, null, 1, "1"))));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertTrue(error.getMessage().contains("Ya hay una línea"));
	}

	private void prepararGuardado() {
		when(entregaRepository.save(any(Entrega.class))).thenAnswer(i -> {
			Entrega entrega = i.getArgument(0);
			entrega.setIdEntrega(1);
			return entrega;
		});
		when(movimientoRepository.save(any(Movimiento.class))).thenAnswer(i -> {
			Movimiento movimiento = i.getArgument(0);
			movimiento.setIdMovimiento(movimientos.incrementAndGet());
			return movimiento;
		});
	}

	private EntregaDTO entrega(LineaEntregaDTO... lineas) {
		EntregaDTO dto = new EntregaDTO();
		dto.setReceptor("Consuelo");
		dto.setLineas(List.of(lineas));
		return dto;
	}

	private LineaEntregaDTO linea(Integer idProducto, Integer idLote, Integer idArea, String cantidad) {
		LineaEntregaDTO linea = new LineaEntregaDTO();
		linea.setIdProducto(idProducto);
		linea.setIdLote(idLote);
		linea.setIdArea(idArea);
		linea.setCantidad(cantidad == null ? null : new BigDecimal(cantidad));
		return linea;
	}

	private Producto producto(int id, String nombre, boolean activo, boolean unaPorArea) {
		Producto producto = new Producto();
		producto.setIdProducto(id);
		producto.setNombre(nombre);
		producto.setUnidad(UnidadMedida.UND);
		producto.setStockMinimo(BigDecimal.ONE);
		producto.setActivo(activo);
		producto.setUnaPorArea(unaPorArea);
		return producto;
	}

	private Area area(int id, String nombre) {
		Area area = new Area();
		area.setIdArea(id);
		area.setNombre(nombre);
		area.setActivo(true);
		return area;
	}

	private Lote lote(int id, Producto producto, String costo, LocalDate vence) {
		Lote lote = new Lote();
		lote.setIdLote(id);
		lote.setProducto(producto);
		lote.setCostoUnitario(new BigDecimal(costo));
		lote.setFechaVencimiento(vence);
		lote.setCantidadInicial(BigDecimal.TEN);
		return lote;
	}

	private LoteConSaldo disponible(Lote lote, String saldo) {
		return new LoteConSaldo(lote, new BigDecimal(saldo));
	}

	private Usuario usuario(String nombre) {
		Usuario usuario = new Usuario();
		usuario.setUsuario(nombre);
		usuario.setClave("HASH");
		usuario.setEstado(true);
		return usuario;
	}
}
