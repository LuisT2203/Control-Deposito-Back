package com.inventario.demo.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.modelo.TipoMovimiento;

/**
 * Calcula saldos a partir de los movimientos. No hay columna de saldo (RN01):
 * la suma sale agrupada por tipo, y el signo lo pone TipoMovimiento, de modo
 * que la regla no se repite en SQL ni en la pantalla.
 */
@Service
public class SaldoService {

	private final MovimientoRepository movimientoRepository;

	public SaldoService(MovimientoRepository movimientoRepository) {
		this.movimientoRepository = movimientoRepository;
	}

	/** Saldo actual de todos los productos que tienen movimientos. */
	@Transactional(readOnly = true)
	public Map<Integer, BigDecimal> saldos() {
		Map<Integer, BigDecimal> saldos = new HashMap<>();
		for (Object[] fila : movimientoRepository.sumasPorProducto()) {
			Integer idProducto = ((Number) fila[0]).intValue();
			saldos.merge(idProducto, efecto(fila[1], fila[2]), BigDecimal::add);
		}
		return saldos;
	}

	@Transactional(readOnly = true)
	public BigDecimal saldoDe(Integer idProducto) {
		if (idProducto == null) {
			return BigDecimal.ZERO;
		}
		return sumar(movimientoRepository.sumasDelProducto(idProducto));
	}

	/** Saldo actual de cada lote de un producto. */
	@Transactional(readOnly = true)
	public Map<Integer, BigDecimal> saldosPorLote(Integer idProducto) {
		Map<Integer, BigDecimal> saldos = new HashMap<>();
		if (idProducto == null) {
			return saldos;
		}
		for (Object[] fila : movimientoRepository.sumasPorLote(idProducto)) {
			Integer idLote = ((Number) fila[0]).intValue();
			saldos.merge(idLote, efecto(fila[1], fila[2]), BigDecimal::add);
		}
		return saldos;
	}

	/** Saldo actual de todos los lotes, para las alertas de vencimiento. */
	@Transactional(readOnly = true)
	public Map<Integer, BigDecimal> saldosPorLote() {
		Map<Integer, BigDecimal> saldos = new HashMap<>();
		for (Object[] fila : movimientoRepository.sumasPorTodosLosLotes()) {
			Integer idLote = ((Number) fila[0]).intValue();
			saldos.merge(idLote, efecto(fila[1], fila[2]), BigDecimal::add);
		}
		return saldos;
	}

	/** Saldo al cierre del día anterior a `fecha`. */
	@Transactional(readOnly = true)
	public BigDecimal saldoAntesDe(Integer idProducto, LocalDate fecha) {
		if (idProducto == null || fecha == null) {
			return BigDecimal.ZERO;
		}
		return sumar(movimientoRepository.sumasAntesDe(idProducto, fecha));
	}

	private BigDecimal sumar(List<Object[]> filas) {
		BigDecimal total = BigDecimal.ZERO;
		for (Object[] fila : filas) {
			total = total.add(efecto(fila[0], fila[1]));
		}
		return total;
	}

	/**
	 * `tipo` y `cantidad` vienen de una consulta agrupada, así que el tipo puede
	 * llegar como enum o como texto según el proveedor.
	 */
	private BigDecimal efecto(Object tipo, Object cantidad) {
		return TipoMovimiento.valueOf(tipo.toString()).aplicadoA((BigDecimal) cantidad);
	}
}
