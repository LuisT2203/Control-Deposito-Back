package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.inventario.demo.Dto.MovimientoDTO;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.utils.ModeloNotFoundException;
import com.inventario.demo.utils.ReglaNegocioException;

@ExtendWith(MockitoExtension.class)
class KardexServiceTest {

	@Mock
	private MovimientoRepository movimientoRepository;
	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private SaldoService saldoService;

	private KardexService service() {
		return new KardexService(movimientoRepository, productoRepository, saldoService);
	}

	@Test
	void kardexMuestraSaldoAntesYDespues_rn12() {
		LocalDate desde = LocalDate.of(2026, 11, 1);
		LocalDate hasta = LocalDate.of(2026, 11, 30);
		when(productoRepository.existsById(1)).thenReturn(true);
		when(saldoService.saldoAntesDe(1, desde)).thenReturn(new BigDecimal("10"));
		when(movimientoRepository.kardex(1, desde, hasta)).thenReturn(List.of(
				movimiento(1, TipoMovimiento.ENTREGA, "3"),
				movimiento(2, TipoMovimiento.INGRESO, "5")));

		List<MovimientoDTO> filas = service().kardex(1, desde, hasta);

		assertEquals(2, filas.size());
		assertEquals(new BigDecimal("10"), filas.get(0).getSaldoAntes());
		assertEquals(new BigDecimal("7"), filas.get(0).getSaldoDespues());
		assertEquals(new BigDecimal("-3"), filas.get(0).getEfecto());
		assertEquals(new BigDecimal("7"), filas.get(1).getSaldoAntes());
		assertEquals(new BigDecimal("12"), filas.get(1).getSaldoDespues());
		assertEquals(new BigDecimal("5"), filas.get(1).getEfecto());
	}

	@Test
	void kardexDeUnProductoInexistenteDevuelveNoEncontrado() {
		when(productoRepository.existsById(99)).thenReturn(false);

		assertThrows(ModeloNotFoundException.class,
				() -> service().kardex(99, null, null));
	}

	@Test
	void kardexConRangoInvertidoEsRechazado() {
		when(productoRepository.existsById(1)).thenReturn(true);

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service().kardex(1, LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 1)));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
	}

	private Movimiento movimiento(int id, TipoMovimiento tipo, String cantidad) {
		Movimiento movimiento = new Movimiento();
		movimiento.setIdMovimiento(id);
		movimiento.setTipo(tipo);
		movimiento.setCantidad(new BigDecimal(cantidad));
		movimiento.setFecha(LocalDate.of(2026, 11, 10));
		return movimiento;
	}
}
