package com.inventario.demo.service;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.MovimientoDTO;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfacesService.IMovimientoService;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.TipoMovimiento;

/**
 * Últimos movimientos para el panel. No calcula saldos: solo cuenta qué pasó,
 * con qué producto y con qué efecto, para leerlo de un vistazo.
 */
@Service
public class MovimientoService implements IMovimientoService {

	private static final int LIMITE_MAXIMO = 20;

	private final MovimientoRepository movimientoRepository;

	public MovimientoService(MovimientoRepository movimientoRepository) {
		this.movimientoRepository = movimientoRepository;
	}

	@Override
	@Transactional(readOnly = true)
	public List<MovimientoDTO> ultimos(int limite) {
		int tope = Math.max(1, Math.min(limite, LIMITE_MAXIMO));
		Pageable pagina = PageRequest.of(0, tope,
				Sort.by(Sort.Order.desc("fecha"), Sort.Order.desc("idMovimiento")));
		return movimientoRepository.findAll(pagina).getContent().stream().map(this::aDto).toList();
	}

	private MovimientoDTO aDto(Movimiento movimiento) {
		MovimientoDTO dto = new MovimientoDTO();
		dto.setIdMovimiento(movimiento.getIdMovimiento());
		dto.setFecha(movimiento.getFecha());
		dto.setTipo(movimiento.getTipo());
		dto.setMotivo(movimiento.getMotivo());
		dto.setCantidad(movimiento.getCantidad());
		dto.setEfecto(movimiento.getTipo().aplicadoA(movimiento.getCantidad()));
		dto.setCostoUnitario(movimiento.getCostoUnitario());
		dto.setIdLote(movimiento.getLote() == null ? null : movimiento.getLote().getIdLote());
		dto.setFechaVencimiento(movimiento.getLote() == null ? null
				: movimiento.getLote().getFechaVencimiento());
		dto.setIdProducto(movimiento.getProducto().getIdProducto());
		dto.setProducto(movimiento.getProducto().getNombre());
		dto.setUnidad(movimiento.getProducto().getUnidad());
		dto.setIdArea(movimiento.getArea() == null ? null : movimiento.getArea().getIdArea());
		dto.setArea(movimiento.getArea() == null ? null : movimiento.getArea().getNombre());
		dto.setIdEntrega(movimiento.getEntrega() == null ? null : movimiento.getEntrega().getIdEntrega());
		dto.setIdIngreso(movimiento.getTipo() == TipoMovimiento.INGRESO && movimiento.getLote() != null
				&& movimiento.getLote().getIngreso() != null
						? movimiento.getLote().getIngreso().getIdIngreso()
						: null);
		dto.setUsuario(movimiento.getUsuario() == null ? null : movimiento.getUsuario().getUsuario());
		dto.setObservacion(movimiento.getObservacion());
		return dto;
	}
}
