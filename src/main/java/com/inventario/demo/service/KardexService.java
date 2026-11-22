package com.inventario.demo.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.MovimientoDTO;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.IKardexService;
import com.inventario.demo.modelo.Area;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.utils.ModeloNotFoundException;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Kárdex de un producto con saldo antes y después de cada fila (RN12). El saldo
 * se calcula sumando movimientos: no se lee ninguna columna de saldo.
 */
@Service
public class KardexService implements IKardexService {

	/** Piso del rango cuando no se indica fecha de inicio. */
	private static final LocalDate PRIMER_DIA = LocalDate.of(2000, 1, 1);

	private final MovimientoRepository movimientoRepository;
	private final ProductoRepository productoRepository;
	private final SaldoService saldoService;

	public KardexService(MovimientoRepository movimientoRepository, ProductoRepository productoRepository,
			SaldoService saldoService) {
		this.movimientoRepository = movimientoRepository;
		this.productoRepository = productoRepository;
		this.saldoService = saldoService;
	}

	@Override
	@Transactional(readOnly = true)
	public List<MovimientoDTO> kardex(Integer idProducto, LocalDate desde, LocalDate hasta) {
		if (idProducto == null || !productoRepository.existsById(idProducto)) {
			throw new ModeloNotFoundException("Producto no encontrado");
		}
		LocalDate inicio = desde == null ? PRIMER_DIA : desde;
		LocalDate fin = hasta == null ? LocalDate.now() : hasta;
		if (inicio.isAfter(fin)) {
			throw new ReglaNegocioException("La fecha desde no puede ser posterior a la fecha hasta",
					HttpStatus.BAD_REQUEST);
		}

		BigDecimal saldo = saldoService.saldoAntesDe(idProducto, inicio);
		List<MovimientoDTO> filas = new ArrayList<>();
		for (Movimiento movimiento : movimientoRepository.kardex(idProducto, inicio, fin)) {
			BigDecimal efecto = movimiento.getTipo().aplicadoA(movimiento.getCantidad());
			MovimientoDTO dto = new MovimientoDTO();
			dto.setIdMovimiento(movimiento.getIdMovimiento());
			dto.setFecha(movimiento.getFecha());
			dto.setTipo(movimiento.getTipo());
			dto.setMotivo(movimiento.getMotivo());
			dto.setCantidad(movimiento.getCantidad());
			dto.setEfecto(efecto);
			dto.setSaldoAntes(saldo);
			saldo = saldo.add(efecto);
			dto.setSaldoDespues(saldo);
			dto.setCostoUnitario(movimiento.getCostoUnitario());
			dto.setIdLote(movimiento.getLote() == null ? null : movimiento.getLote().getIdLote());
			dto.setFechaVencimiento(
					movimiento.getLote() == null ? null : movimiento.getLote().getFechaVencimiento());
			Area area = movimiento.getArea();
			dto.setIdArea(area == null ? null : area.getIdArea());
			dto.setArea(area == null ? null : area.getNombre());
			if (movimiento.getProducto() != null) {
				dto.setIdProducto(movimiento.getProducto().getIdProducto());
				dto.setProducto(movimiento.getProducto().getNombre());
				dto.setUnidad(movimiento.getProducto().getUnidad());
			}
			dto.setIdEntrega(movimiento.getEntrega() == null ? null : movimiento.getEntrega().getIdEntrega());
			dto.setIdIngreso(movimiento.getTipo() == TipoMovimiento.INGRESO && movimiento.getLote() != null
					&& movimiento.getLote().getIngreso() != null
							? movimiento.getLote().getIngreso().getIdIngreso()
							: null);
			dto.setUsuario(movimiento.getUsuario() == null ? null : movimiento.getUsuario().getUsuario());
			dto.setObservacion(movimiento.getObservacion());
			filas.add(dto);
		}
		return filas;
	}
}
