package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.modelo.TipoMovimiento;

@ExtendWith(MockitoExtension.class)
class SaldoServiceTest {

	@Mock
	private MovimientoRepository movimientoRepository;

	@Test
	void elSaldoSumaYRestaLosMovimientos_rn01() {
		when(movimientoRepository.sumasPorProducto()).thenReturn(List.of(
				new Object[] { 1, TipoMovimiento.INGRESO, new BigDecimal("10") },
				new Object[] { 1, TipoMovimiento.ENTREGA, new BigDecimal("3") },
				new Object[] { 2, TipoMovimiento.INGRESO, new BigDecimal("4") }));

		Map<Integer, BigDecimal> saldos = new SaldoService(movimientoRepository).saldos();

		assertEquals(new BigDecimal("7"), saldos.get(1));
		assertEquals(new BigDecimal("4"), saldos.get(2));
	}

	@Test
	void elSaldoDeUnSoloProductoTambienDescuenta_baja_rn01() {
		when(movimientoRepository.sumasDelProducto(1)).thenReturn(List.of(
				new Object[] { TipoMovimiento.INGRESO, new BigDecimal("10") },
				new Object[] { TipoMovimiento.BAJA, new BigDecimal("2") },
				new Object[] { TipoMovimiento.AJUSTE_MAS, new BigDecimal("1") }));

		assertEquals(new BigDecimal("9"), new SaldoService(movimientoRepository).saldoDe(1));
	}

	@Test
	void elSaldoDeCadaLoteSeCalculaPorSeparado_rn02() {
		when(movimientoRepository.sumasPorLote(1)).thenReturn(List.of(
				new Object[] { 10, TipoMovimiento.INGRESO, new BigDecimal("20") },
				new Object[] { 10, TipoMovimiento.ENTREGA, new BigDecimal("6") },
				new Object[] { 11, TipoMovimiento.INGRESO, new BigDecimal("5") }));

		Map<Integer, BigDecimal> saldos = new SaldoService(movimientoRepository).saldosPorLote(1);

		assertEquals(new BigDecimal("14"), saldos.get(10));
		assertEquals(new BigDecimal("5"), saldos.get(11));
	}

	@Test
	void elSaldoAntesDeUnaFechaEsElCierreDelDiaAnterior_rn12() {
		LocalDate desde = LocalDate.of(2026, 11, 10);
		when(movimientoRepository.sumasAntesDe(1, desde)).thenReturn(List.of(
				new Object[] { TipoMovimiento.INGRESO, new BigDecimal("20") },
				new Object[] { TipoMovimiento.DEVOLUCION, new BigDecimal("1") }));

		assertEquals(new BigDecimal("21"), new SaldoService(movimientoRepository).saldoAntesDe(1, desde));
	}
}
