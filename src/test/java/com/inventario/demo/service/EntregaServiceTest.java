package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.inventario.demo.Dto.EntregaDTO;
import com.inventario.demo.Dto.EntregaResumenDTO;
import com.inventario.demo.Dto.LineaEntregaDTO;
import com.inventario.demo.Dto.TotalEntregaDTO;
import com.inventario.demo.interfaces.AreaProductoRepository;
import com.inventario.demo.interfaces.AreaRepository;
import com.inventario.demo.interfaces.EntregaRepository;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.PeriodoAreaRepository;
import com.inventario.demo.interfaces.PersonaRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.ILoteService;
import com.inventario.demo.modelo.Area;
import com.inventario.demo.modelo.Entrega;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.LoteConSaldo;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.PeriodoArea;
import com.inventario.demo.modelo.Persona;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.TipoEntrega;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ModeloNotFoundException;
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
	private PersonaRepository personaRepository;
	@Mock
	private ILoteService loteService;
	@Mock
	private AuditoriaService auditoria;

	private EntregaService service;
	private final AtomicInteger movimientos = new AtomicInteger();

	@BeforeEach
	void setUp() {
		service = new EntregaService(entregaRepository, movimientoRepository, productoRepository, loteRepository,
				areaRepository, areaProductoRepository, periodoAreaRepository, personaRepository, loteService,
				auditoria);
		lenient().when(auditoria.usuarioActual()).thenReturn(usuario("mary"));
		lenient().when(personaRepository.findById(1)).thenReturn(Optional.of(persona(1, "Consuelo", true)));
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
	void laRepeticionEnMenosDe24HorasPideConfirmacion() {
		Producto papel = producto(1, "Papel higiénico", true, true);
		when(productoRepository.findById(1)).thenReturn(Optional.of(papel));
		when(loteService.disponibles(papel)).thenReturn(List.of(disponible(lote(10, papel, "150", null), "40")));
		when(areaRepository.findById(1)).thenReturn(Optional.of(area(1, "Baño 1")));
		when(areaProductoRepository.existsByAreaIdAreaAndProductoIdProducto(1, 1)).thenReturn(true);
		when(movimientoRepository.ultimaEntregaEn(1, 1)).thenReturn(LocalDateTime.now().minusHours(2));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(entrega(linea(1, null, 1, "1"))));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		assertTrue(error.getMessage().contains("menos de 24 horas"));
		verify(entregaRepository, never()).save(any(Entrega.class));
	}

	@Test
	void laRepeticionSePermiteConConfirmacion() {
		Producto papel = producto(1, "Papel higiénico", true, true);
		when(productoRepository.findById(1)).thenReturn(Optional.of(papel));
		when(loteService.disponibles(papel)).thenReturn(List.of(disponible(lote(10, papel, "150", null), "40")));
		when(areaRepository.findById(1)).thenReturn(Optional.of(area(1, "Baño 1")));
		when(areaProductoRepository.existsByAreaIdAreaAndProductoIdProducto(1, 1)).thenReturn(true);
		prepararGuardado();

		EntregaDTO dto = entrega(linea(1, null, 1, "1"));
		dto.setConfirmarRepeticion(true);
		EntregaDTO respuesta = service.registrar(dto);

		assertEquals(1, respuesta.getMovimientos().size());
	}

	@Test
	void elJabonAbrePeriodoIgualQueElPapel_rn28() {
		Producto jabon = producto(3, "Jabón líquido", true, true);
		when(productoRepository.findById(3)).thenReturn(Optional.of(jabon));
		when(loteService.disponibles(jabon)).thenReturn(List.of(disponible(lote(30, jabon, "20", null), "10")));
		when(areaRepository.findById(1)).thenReturn(Optional.of(area(1, "Baño 1")));
		when(areaProductoRepository.existsByAreaIdAreaAndProductoIdProducto(1, 3)).thenReturn(true);
		prepararGuardado();

		service.registrar(entrega(linea(3, null, 1, "1")));

		ArgumentCaptor<PeriodoArea> nuevo = ArgumentCaptor.forClass(PeriodoArea.class);
		verify(periodoAreaRepository).save(nuevo.capture());
		assertEquals(3, nuevo.getValue().getProducto().getIdProducto());
		assertEquals(LocalDate.now(), nuevo.getValue().getFechaInicio());
		assertNull(nuevo.getValue().getFechaFin());
	}

	@Test
	void cierreYAperturaVanEnLaMismaTransaccion_d30() {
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

		InOrder orden = inOrder(periodoAreaRepository);
		orden.verify(periodoAreaRepository).saveAndFlush(any(PeriodoArea.class));
		orden.verify(periodoAreaRepository).save(any(PeriodoArea.class));
	}

	@Test
	void laLineaAlPersonalNoAbrePeriodo_rn04() {
		Producto detergente = producto(4, "Detergente", true, false);
		when(productoRepository.findById(4)).thenReturn(Optional.of(detergente));
		when(loteService.disponibles(detergente))
				.thenReturn(List.of(disponible(lote(12, detergente, "2500", null), "9")));
		prepararGuardado();

		service.registrar(personal(linea(4, null, null, "1")));

		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(captor.capture());
		assertNull(captor.getValue().getArea());
		verify(periodoAreaRepository, never()).save(any(PeriodoArea.class));
		verify(periodoAreaRepository, never()).saveAndFlush(any(PeriodoArea.class));
	}

	@Test
	void elegirAQuienSeEntregaEsObligatorio_d43() {
		EntregaDTO dto = entrega(linea(1, null, 1, "1"));
		dto.setIdPersona(null);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.registrar(dto));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertTrue(error.getMessage().contains("quién recibe"));
		verify(entregaRepository, never()).save(any(Entrega.class));
	}

	@Test
	void elReceptorTieneQueSerUnaPersonaActiva_rn03_d43() {
		when(personaRepository.findById(1)).thenReturn(Optional.of(persona(1, "Consuelo", false)));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(entrega(linea(1, null, 1, "1"))));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		assertTrue(error.getMessage().contains("no está disponible"));
		verify(entregaRepository, never()).save(any(Entrega.class));
	}

	@Test
	void laEntregaNecesitaAlMenosUnaLinea() {
		EntregaDTO dto = new EntregaDTO();
		dto.setIdPersona(1);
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
		verify(periodoAreaRepository, never()).save(any(PeriodoArea.class));
		verify(periodoAreaRepository, never()).saveAndFlush(any(PeriodoArea.class));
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
	void laCantidadMayorAUnoSePermiteAlPersonal() {
		Producto detergente = producto(4, "Detergente", true, false);
		when(productoRepository.findById(4)).thenReturn(Optional.of(detergente));
		when(loteService.disponibles(detergente))
				.thenReturn(List.of(disponible(lote(12, detergente, "2500", null), "9")));
		prepararGuardado();

		service.registrar(personal(linea(4, null, null, "3")));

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
				() -> service.registrar(personal(linea(4, null, null, "10"))));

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
		Producto detergente = producto(4, "Detergente", true, false);
		when(productoRepository.findById(4)).thenReturn(Optional.of(detergente));
		when(loteService.disponibles(detergente))
				.thenReturn(List.of(disponible(lote(12, detergente, "2500", null), "40")));
		prepararGuardado();

		service.registrar(personal(linea(4, null, null, "1")));

		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(captor.capture());
		assertEquals(new BigDecimal("2500"), captor.getValue().getCostoUnitario());
	}

	@Test
	void sugiereElLoteQueVencePrimero_rn23() {
		Producto detergente = producto(4, "Detergente", true, false);
		when(productoRepository.findById(4)).thenReturn(Optional.of(detergente));
		Lote viejo = lote(11, detergente, "2500", LocalDate.now().plusMonths(1));
		Lote nuevo = lote(12, detergente, "2600", LocalDate.now().plusMonths(6));
		when(loteService.disponibles(detergente))
				.thenReturn(List.of(disponible(viejo, "4"), disponible(nuevo, "4")));
		prepararGuardado();

		service.registrar(personal(linea(4, null, null, "1")));

		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(captor.capture());
		assertEquals(11, captor.getValue().getLote().getIdLote());
	}

	@Test
	void saltaElLoteQueNoAlcanzaYSigueConElSiguiente() {
		Producto detergente = producto(4, "Detergente", true, false);
		when(productoRepository.findById(4)).thenReturn(Optional.of(detergente));
		Lote casiAgotado = lote(11, detergente, "2500", LocalDate.now().plusMonths(1));
		Lote completo = lote(12, detergente, "2600", LocalDate.now().plusMonths(6));
		when(loteService.disponibles(detergente))
				.thenReturn(List.of(disponible(casiAgotado, "0.5"), disponible(completo, "4")));
		prepararGuardado();

		service.registrar(personal(linea(4, null, null, "1")));

		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(captor.capture());
		assertEquals(12, captor.getValue().getLote().getIdLote());
	}

	@Test
	void guardaQuienEntrego_rn24() {
		Producto detergente = producto(4, "Detergente", true, false);
		when(productoRepository.findById(4)).thenReturn(Optional.of(detergente));
		when(loteService.disponibles(detergente))
				.thenReturn(List.of(disponible(lote(12, detergente, "2500", null), "40")));
		prepararGuardado();

		EntregaDTO respuesta = service.registrar(personal(linea(4, null, null, "1")));

		assertEquals("mary", respuesta.getUsuario());
		assertEquals("Consuelo", respuesta.getReceptor());
		ArgumentCaptor<Entrega> captor = ArgumentCaptor.forClass(Entrega.class);
		verify(entregaRepository).save(captor.capture());
		assertEquals("mary", captor.getValue().getUsuario().getUsuario());
		assertEquals("Consuelo", captor.getValue().getPersona().getNombre());
		assertEquals(LocalDate.now(), captor.getValue().getFecha());
		assertEquals(TipoEntrega.PERSONAL, captor.getValue().getTipo());
	}

	@Test
	void rechazaLoteDeOtroProducto() {
		Producto detergente = producto(4, "Detergente", true, false);
		Producto toalla = producto(2, "Papel toalla", true, true);
		when(productoRepository.findById(4)).thenReturn(Optional.of(detergente));
		when(loteService.disponibles(detergente)).thenReturn(List.of());
		when(loteRepository.findById(99)).thenReturn(Optional.of(lote(99, toalla, "300", null)));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(personal(linea(4, 99, null, "1"))));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertTrue(error.getMessage().contains("no es de"));
	}

	@Test
	void rechazaUnLoteVencido() {
		Producto detergente = producto(4, "Detergente", true, false);
		when(productoRepository.findById(4)).thenReturn(Optional.of(detergente));
		Lote vencido = lote(11, detergente, "2500", LocalDate.now().minusDays(1));
		when(loteService.disponibles(detergente)).thenReturn(List.of(disponible(vencido, "4")));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(personal(linea(4, null, null, "1"))));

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

	@Test
	void lasEntregasSeFiltranPorPersonaYFecha_rf21() {
		when(entregaRepository.buscar(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), TipoEntrega.AREA, 1,
				null, null))
				.thenReturn(List.of(entregaGuardada(5, LocalDate.of(2026, 11, 18), persona(1, "Consuelo", true))));
		when(movimientoRepository.resumenDeEntregas(List.of(5)))
				.thenReturn(List.<Object[]>of(new Object[] { 5, 12L, 6L, 0L, new BigDecimal("3600") }));

		List<EntregaResumenDTO> historial = service.listar(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
				TipoEntrega.AREA, 1, null, null);

		assertEquals(1, historial.size());
		assertEquals("Consuelo", historial.get(0).getReceptor());
		assertEquals(12, historial.get(0).getCantidadLineas());
		assertEquals(6, historial.get(0).getCantidadDestinos());
		assertEquals(new BigDecimal("3600"), historial.get(0).getTotal());
		assertEquals("mary", historial.get(0).getUsuario());
	}

	@Test
	void elFiltroPorAreaEncuentraLaEntregaConVariosDestinos_rf21() {
		when(entregaRepository.buscar(any(), any(), any(), any(), eq(1), any()))
				.thenReturn(List.of(entregaGuardada(9, LocalDate.now(), persona(1, "Consuelo", true))));
		when(movimientoRepository.resumenDeEntregas(List.of(9)))
				.thenReturn(List.<Object[]>of(new Object[] { 9, 3L, 2L, 1L, new BigDecimal("500") }));

		List<EntregaResumenDTO> historial = service.listar(null, null, null, null, 1, null);

		assertEquals(1, historial.size());
		assertEquals(3, historial.get(0).getCantidadDestinos());
		verify(entregaRepository).buscar(LocalDate.now().withDayOfMonth(1), LocalDate.now(), null, null, 1, null);
	}

	@Test
	void sinRangoTomaElMesEnCurso_rf21() {
		when(entregaRepository.buscar(any(), any(), any(), any(), any(), any())).thenReturn(List.of());

		service.listar(null, null, null, null, null, null);

		ArgumentCaptor<LocalDate> desde = ArgumentCaptor.forClass(LocalDate.class);
		ArgumentCaptor<LocalDate> hasta = ArgumentCaptor.forClass(LocalDate.class);
		verify(entregaRepository).buscar(desde.capture(), hasta.capture(), any(), any(), any(), any());
		assertEquals(LocalDate.now().withDayOfMonth(1), desde.getValue());
		assertEquals(LocalDate.now(), hasta.getValue());
	}

	@Test
	void elFiltroPorTipoSeparaLosDosCircuitos_rf22() {
		when(entregaRepository.buscar(any(), any(), eq(TipoEntrega.PERSONAL), any(), any(), any()))
				.thenReturn(List.of(entregaGuardada(12, LocalDate.now(), persona(1, "Consuelo", true))));
		when(movimientoRepository.resumenDeEntregas(List.of(12)))
				.thenReturn(List.<Object[]>of(new Object[] { 12, 2L, 0L, 2L, new BigDecimal("300") }));

		List<EntregaResumenDTO> historial = service.listar(null, null, TipoEntrega.PERSONAL, 1, null, null);

		assertEquals(1, historial.size());
		assertEquals(1, historial.get(0).getCantidadDestinos());
		verify(entregaRepository).buscar(any(), any(), eq(TipoEntrega.PERSONAL), eq(1), any(), any());
	}

	@Test
	void losTotalesSeAgrupanPorProducto_rf21() {
		when(movimientoRepository.totalesDeEntregas(any(), any(), any(), eq(1), any(), any()))
				.thenReturn(List.<Object[]>of(new Object[] { 1, "Papel higiénico", UnidadMedida.UND,
						new BigDecimal("24"), new BigDecimal("3600") }));

		List<TotalEntregaDTO> totales = service.totales(null, null, null, 1, null, null);

		assertEquals(1, totales.size());
		assertEquals("Papel higiénico", totales.get(0).getProducto());
		assertEquals(new BigDecimal("24"), totales.get(0).getCantidad());
		assertEquals(new BigDecimal("3600"), totales.get(0).getCosto());
		verify(movimientoRepository).totalesDeEntregas(LocalDate.now().withDayOfMonth(1), LocalDate.now(), null, 1,
				null, null);
	}

	@Test
	void rangoInvertidoSeRechaza() {
		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.listar(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 1), null, null, null, null));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(entregaRepository, never()).buscar(any(), any(), any(), any(), any(), any());
	}

	@Test
	void elDetalleTraeCadaLineaConSuAreaYSuLote() {
		Persona consuelo = persona(1, "Consuelo", true);
		when(entregaRepository.findById(4)).thenReturn(Optional.of(entregaGuardada(4, LocalDate.now(), consuelo)));
		Producto papel = producto(1, "Papel higiénico", true, true);
		Movimiento movimiento = new Movimiento();
		movimiento.setIdMovimiento(70);
		movimiento.setProducto(papel);
		movimiento.setLote(lote(10, papel, "150", null));
		movimiento.setArea(area(1, "Baño 1"));
		movimiento.setCantidad(BigDecimal.ONE);
		movimiento.setCostoUnitario(new BigDecimal("150"));
		when(movimientoRepository.deLaEntrega(4)).thenReturn(List.of(movimiento));

		EntregaDTO detalle = service.detalle(4);

		assertEquals(4, detalle.getIdEntrega());
		assertEquals("Consuelo", detalle.getReceptor());
		assertEquals(1, detalle.getMovimientos().size());
		assertEquals("Baño 1", detalle.getMovimientos().get(0).getArea());
		assertEquals(10, detalle.getMovimientos().get(0).getIdLote());
	}

	@Test
	void unaEntregaDeAreaSinAreaSeRechaza_d45() {
		Producto papel = producto(1, "Papel higiénico", true, true);
		when(productoRepository.findById(1)).thenReturn(Optional.of(papel));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(entrega(linea(1, null, null, "1"))));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertTrue(error.getMessage().contains("necesita el área"));
		verify(entregaRepository, never()).save(any(Entrega.class));
	}

	@Test
	void unaEntregaAlPersonalNoLlevaArea_rn37() {
		Producto detergente = producto(4, "Detergente", true, false);
		when(productoRepository.findById(4)).thenReturn(Optional.of(detergente));

		EntregaDTO dto = entrega(linea(4, null, 1, "1"));
		dto.setTipo(TipoEntrega.PERSONAL);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.registrar(dto));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertTrue(error.getMessage().contains("no lleva área"));
		verify(entregaRepository, never()).save(any(Entrega.class));
	}

	@Test
	void laEntregaAlPersonalNoAbrePeriodo_rn37() {
		Producto detergente = producto(4, "Detergente", true, false);
		when(productoRepository.findById(4)).thenReturn(Optional.of(detergente));
		when(loteService.disponibles(detergente))
				.thenReturn(List.of(disponible(lote(12, detergente, "2500", null), "10")));
		prepararGuardado();

		EntregaDTO dto = entrega(linea(4, null, null, "2"));
		dto.setTipo(TipoEntrega.PERSONAL);
		service.registrar(dto);

		verify(periodoAreaRepository, never()).save(any(PeriodoArea.class));
		verify(periodoAreaRepository, never()).saveAndFlush(any(PeriodoArea.class));
		ArgumentCaptor<Entrega> captor = ArgumentCaptor.forClass(Entrega.class);
		verify(entregaRepository).save(captor.capture());
		assertEquals(TipoEntrega.PERSONAL, captor.getValue().getTipo());
	}

	@Test
	void laEntregaAlPersonalNoOfreceLosProductosDeArea_rn38() {
		Producto papel = producto(1, "Papel higiénico", true, true);
		when(productoRepository.findById(1)).thenReturn(Optional.of(papel));

		EntregaDTO dto = entrega(linea(1, null, null, "2"));
		dto.setTipo(TipoEntrega.PERSONAL);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.registrar(dto));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertTrue(error.getMessage().contains("por área"));
		verify(entregaRepository, never()).save(any(Entrega.class));
	}

	@Test
	void elDetalleDeUnaEntregaInexistenteDaNoEncontrado() {
		when(entregaRepository.findById(99)).thenReturn(Optional.empty());

		assertThrows(ModeloNotFoundException.class, () -> service.detalle(99));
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
		dto.setTipo(TipoEntrega.AREA);
		dto.setIdPersona(1);
		dto.setLineas(List.of(lineas));
		return dto;
	}

	private EntregaDTO personal(LineaEntregaDTO... lineas) {
		EntregaDTO dto = entrega(lineas);
		dto.setTipo(TipoEntrega.PERSONAL);
		return dto;
	}

	private Entrega entregaGuardada(int id, LocalDate fecha, Persona persona) {
		Entrega entrega = new Entrega();
		entrega.setIdEntrega(id);
		entrega.setFecha(fecha);
		entrega.setPersona(persona);
		entrega.setUsuario(usuario("mary"));
		entrega.setCreadoEn(java.time.LocalDateTime.now());
		return entrega;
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
