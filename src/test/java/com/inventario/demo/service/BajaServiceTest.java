package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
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
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.ILoteService;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.LoteConSaldo;
import com.inventario.demo.modelo.MotivoBaja;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

@ExtendWith(MockitoExtension.class)
class BajaServiceTest {

	@Mock
	private MovimientoRepository movimientoRepository;
	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private LoteRepository loteRepository;
	@Mock
	private ILoteService loteService;
	@Mock
	private AuditoriaService auditoria;

	private BajaService service;

	@BeforeEach
	void setUp() {
		service = new BajaService(movimientoRepository, productoRepository, loteRepository, loteService, auditoria);
		lenient().when(auditoria.usuarioActual()).thenReturn(usuario("mary"));
	}

	@Test
	void bajaSinMotivoEsRechazada() {
		BajaDTO dto = dto(1, new BigDecimal("1"));
		dto.setMotivo(null);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.registrar(dto));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(movimientoRepository, never()).save(any(Movimiento.class));
	}

	@Test
	void productoTerminadoDescuentaUnaUnidad_rn18() {
		Producto detergente = producto(4, "Detergente en polvo", true);
		detergente.setDescuentaAlTerminar(true);
		when(productoRepository.findById(4)).thenReturn(Optional.of(detergente));
		Lote lote = lote(12, detergente, "25.00");
		when(loteService.disponibles(detergente)).thenReturn(List.of(disponible(lote, "3")));
		when(movimientoRepository.save(any(Movimiento.class))).thenAnswer(i -> {
			Movimiento guardado = i.getArgument(0);
			guardado.setIdMovimiento(51);
			return guardado;
		});

		BajaDTO dto = dto(4, BigDecimal.ONE);
		dto.setMotivo(MotivoBaja.PRODUCTO_TERMINADO);
		BajaResultadoDTO resultado = service.registrar(dto);

		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(captor.capture());
		Movimiento guardado = captor.getValue();
		assertEquals(TipoMovimiento.BAJA, guardado.getTipo());
		assertEquals(MotivoBaja.PRODUCTO_TERMINADO, guardado.getMotivo());
		assertEquals(new BigDecimal("1"), guardado.getCantidad());
		assertEquals(4, guardado.getProducto().getIdProducto());
		assertEquals("Detergente en polvo", resultado.getProducto());
	}

	@Test
	void productoTerminadoSoloAplicaAProductosMarcados_rn18() {
		Producto ambientador = producto(5, "Ambientador en aerosol", true);
		when(productoRepository.findById(5)).thenReturn(Optional.of(ambientador));

		BajaDTO dto = dto(5, BigDecimal.ONE);
		dto.setMotivo(MotivoBaja.PRODUCTO_TERMINADO);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.registrar(dto));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(movimientoRepository, never()).save(any(Movimiento.class));
	}

	@Test
	void productoTerminadoDescuentaSoloUnaUnidad_rn18() {
		Producto ambientador = producto(5, "Ambientador en bidón", true);
		ambientador.setDescuentaAlTerminar(true);
		when(productoRepository.findById(5)).thenReturn(Optional.of(ambientador));

		BajaDTO dto = dto(5, new BigDecimal("2"));
		dto.setMotivo(MotivoBaja.PRODUCTO_TERMINADO);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.registrar(dto));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(movimientoRepository, never()).save(any(Movimiento.class));
	}

	@Test
	void noSeDaDeBajaMasQueElSaldo_rn02() {
		Producto jabon = producto(3, "Jabón líquido", true);
		when(productoRepository.findById(3)).thenReturn(Optional.of(jabon));
		Lote lote = lote(11, jabon, "8.00");
		when(loteRepository.findById(11)).thenReturn(Optional.of(lote));
		when(loteService.disponibles(jabon)).thenReturn(List.of(disponible(lote, "1")));

		BajaDTO dto = dto(3, new BigDecimal("2"));
		dto.setIdLote(11);
		dto.setMotivo(MotivoBaja.VENCIMIENTO);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.registrar(dto));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		assertEquals("El lote 11 tiene 1 disponible", error.getMessage());
		verify(movimientoRepository, never()).save(any(Movimiento.class));
	}

	@Test
	void laBajaUsaElCostoDelLote_rn13() {
		Producto jabon = producto(3, "Jabón líquido", true);
		when(productoRepository.findById(3)).thenReturn(Optional.of(jabon));
		Lote lote = lote(11, jabon, "8.50");
		when(loteService.disponibles(jabon)).thenReturn(List.of(disponible(lote, "9")));
		when(movimientoRepository.save(any(Movimiento.class))).thenAnswer(i -> i.getArgument(0));

		BajaDTO dto = dto(3, BigDecimal.ONE);
		dto.setMotivo(MotivoBaja.DANO);
		service.registrar(dto);

		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(captor.capture());
		assertEquals(new BigDecimal("8.50"), captor.getValue().getCostoUnitario());
		assertEquals(11, captor.getValue().getLote().getIdLote());
	}

	@Test
	void laBajaDeUnProductoInactivoSeRechaza() {
		Producto jabon = producto(3, "Jabón líquido", false);
		when(productoRepository.findById(3)).thenReturn(Optional.of(jabon));

		BajaDTO dto = dto(3, BigDecimal.ONE);
		dto.setMotivo(MotivoBaja.OTRO);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.registrar(dto));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		verify(movimientoRepository, never()).save(any(Movimiento.class));
	}

	private BajaDTO dto(int idProducto, BigDecimal cantidad) {
		BajaDTO dto = new BajaDTO();
		dto.setIdProducto(idProducto);
		dto.setCantidad(cantidad);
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

	private Lote lote(int id, Producto producto, String costo) {
		Lote lote = new Lote();
		lote.setIdLote(id);
		lote.setProducto(producto);
		lote.setCostoUnitario(new BigDecimal(costo));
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
