package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.inventario.demo.Dto.BajaDTO;
import com.inventario.demo.Dto.BajaResultadoDTO;
import com.inventario.demo.Dto.DevolucionDTO;
import com.inventario.demo.Dto.DevolucionResultadoDTO;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfacesService.IBajaService;
import com.inventario.demo.modelo.Area;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.MotivoBaja;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

@ExtendWith(MockitoExtension.class)
class DevolucionServiceTest {

	@Mock
	private MovimientoRepository movimientoRepository;
	@Mock
	private IBajaService bajaService;
	@Mock
	private AuditoriaService auditoria;

	private DevolucionService service;

	@BeforeEach
	void setUp() {
		service = new DevolucionService(movimientoRepository, bajaService, auditoria);
		lenient().when(auditoria.usuarioActual()).thenReturn(usuario("mary"));
	}

	@Test
	void devolucionNoSuperaLoEntregado_rn25() {
		when(movimientoRepository.findById(70)).thenReturn(Optional.of(origen("1")));
		when(movimientoRepository.sumaDevueltaPorOrigen(TipoMovimiento.DEVOLUCION, List.of(70)))
				.thenReturn(List.of());

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(devolucion(70, "2", false)));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		assertEquals("De esa línea quedan 1 sin devolver", error.getMessage());
		verify(movimientoRepository, never()).save(any(Movimiento.class));
	}

	@Test
	void devolucionAcumuladaNoSuperaElTotal_d18() {
		when(movimientoRepository.findById(70)).thenReturn(Optional.of(origen("3")));
		when(movimientoRepository.sumaDevueltaPorOrigen(TipoMovimiento.DEVOLUCION, List.of(70)))
				.thenReturn(List.<Object[]>of(new Object[] { 70, new BigDecimal("2") }));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(devolucion(70, "2", false)));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		assertEquals("De esa línea quedan 1 sin devolver", error.getMessage());
	}

	@Test
	void devolucionVuelveAlMismoLote_d35() {
		Movimiento origen = origen("2");
		when(movimientoRepository.findById(70)).thenReturn(Optional.of(origen));
		when(movimientoRepository.sumaDevueltaPorOrigen(any(), anyList())).thenReturn(List.of());
		when(movimientoRepository.save(any(Movimiento.class))).thenAnswer(i -> {
			Movimiento guardado = i.getArgument(0);
			guardado.setIdMovimiento(80);
			return guardado;
		});

		DevolucionResultadoDTO resultado = service.registrar(devolucion(70, "1", false));

		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(captor.capture());
		Movimiento guardado = captor.getValue();
		assertEquals(TipoMovimiento.DEVOLUCION, guardado.getTipo());
		assertEquals(10, guardado.getLote().getIdLote());
		assertEquals(new BigDecimal("1.50"), guardado.getCostoUnitario());
		assertEquals(70, guardado.getMovimientoOrigen().getIdMovimiento());
		assertEquals(1, guardado.getArea().getIdArea());
		assertEquals("Se devolvió el rollo que sobró", resultado.getObservacion());
		assertNull(resultado.getIdMovimientoBaja());
	}

	@Test
	void laDevolucionExigeObservacion_rn25() {
		DevolucionDTO dto = devolucion(70, "1", false);
		dto.setObservacion("   ");

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.registrar(dto));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(movimientoRepository, never()).save(any(Movimiento.class));
	}

	@Test
	void soloSeDevuelveLoQueSalioEnUnaEntrega() {
		Movimiento baja = origen("1");
		baja.setTipo(TipoMovimiento.BAJA);
		when(movimientoRepository.findById(70)).thenReturn(Optional.of(baja));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(devolucion(70, "1", false)));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(movimientoRepository, never()).save(any(Movimiento.class));
	}

	/**
	 * Un producto roto ya salió del depósito: primero vuelve a su lote y después
	 * se descarta con motivo de daño (D38).
	 */
	@Test
	void elRotoVuelveAlLoteYSeDaDeBaja_d38() {
		when(movimientoRepository.findById(70)).thenReturn(Optional.of(origen("1")));
		when(movimientoRepository.sumaDevueltaPorOrigen(any(), anyList())).thenReturn(List.of());
		when(movimientoRepository.save(any(Movimiento.class))).thenAnswer(i -> i.getArgument(0));
		when(bajaService.registrar(any(BajaDTO.class))).thenReturn(baja(88));

		service.registrar(devolucion(70, "1", true));

		ArgumentCaptor<BajaDTO> captor = ArgumentCaptor.forClass(BajaDTO.class);
		verify(bajaService).registrar(captor.capture());
		BajaDTO baja = captor.getValue();
		assertEquals(MotivoBaja.DANO, baja.getMotivo());
		assertEquals(10, baja.getIdLote());
		assertEquals(new BigDecimal("1"), baja.getCantidad());
	}

	@Test
	void devolverYDescartarRegistraDosMovimientos_d39() {
		when(movimientoRepository.findById(70)).thenReturn(Optional.of(origen("1")));
		when(movimientoRepository.sumaDevueltaPorOrigen(any(), anyList())).thenReturn(List.of());
		when(movimientoRepository.save(any(Movimiento.class))).thenAnswer(i -> {
			Movimiento guardado = i.getArgument(0);
			guardado.setIdMovimiento(80);
			return guardado;
		});
		when(bajaService.registrar(any(BajaDTO.class))).thenReturn(baja(88));

		DevolucionResultadoDTO resultado = service.registrar(devolucion(70, "1", true));

		verify(movimientoRepository).save(any(Movimiento.class));
		verify(bajaService).registrar(any(BajaDTO.class));
		assertEquals(80, resultado.getIdMovimiento());
		assertEquals(88, resultado.getIdMovimientoBaja());
	}

	private DevolucionDTO devolucion(int idOrigen, String cantidad, boolean descartar) {
		DevolucionDTO dto = new DevolucionDTO();
		dto.setIdMovimientoOrigen(idOrigen);
		dto.setCantidad(new BigDecimal(cantidad));
		dto.setObservacion("Se devolvió el rollo que sobró");
		dto.setDescartar(descartar);
		return dto;
	}

	private Movimiento origen(String cantidad) {
		Producto producto = new Producto();
		producto.setIdProducto(1);
		producto.setNombre("Papel higiénico doble hoja");

		Lote lote = new Lote();
		lote.setIdLote(10);
		lote.setProducto(producto);
		lote.setCostoUnitario(new BigDecimal("1.50"));

		Area area = new Area();
		area.setIdArea(1);
		area.setNombre("Baño 1");

		Movimiento movimiento = new Movimiento();
		movimiento.setIdMovimiento(70);
		movimiento.setTipo(TipoMovimiento.ENTREGA);
		movimiento.setProducto(producto);
		movimiento.setLote(lote);
		movimiento.setArea(area);
		movimiento.setCantidad(new BigDecimal(cantidad));
		movimiento.setCostoUnitario(new BigDecimal("1.50"));
		movimiento.setFecha(LocalDate.now());
		return movimiento;
	}

	private BajaResultadoDTO baja(int id) {
		BajaResultadoDTO baja = new BajaResultadoDTO();
		baja.setIdMovimiento(id);
		return baja;
	}

	private Usuario usuario(String nombre) {
		Usuario usuario = new Usuario();
		usuario.setUsuario(nombre);
		usuario.setClave("HASH");
		usuario.setEstado(true);
		return usuario;
	}
}
