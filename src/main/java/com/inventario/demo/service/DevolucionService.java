package com.inventario.demo.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.BajaDTO;
import com.inventario.demo.Dto.DevolucionDTO;
import com.inventario.demo.Dto.DevolucionResultadoDTO;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfacesService.IBajaService;
import com.inventario.demo.interfacesService.IDevolucionService;
import com.inventario.demo.modelo.MotivoBaja;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Devolución de lo que salió en una entrega. Vuelve al lote y al costo del
 * movimiento de origen (D35), apunta a la línea y no a la cabecera (D18), y el
 * tope se controla sobre el acumulado: devolver dos veces un producto de tres
 * unidades no puede pasar de tres (RN25).
 */
@Service
public class DevolucionService implements IDevolucionService {

	private static final int OBSERVACION_MAXIMA = 255;

	private final MovimientoRepository movimientoRepository;
	private final IBajaService bajaService;
	private final AuditoriaService auditoria;

	public DevolucionService(MovimientoRepository movimientoRepository, IBajaService bajaService,
			AuditoriaService auditoria) {
		this.movimientoRepository = movimientoRepository;
		this.bajaService = bajaService;
		this.auditoria = auditoria;
	}

	@Override
	@Transactional
	public DevolucionResultadoDTO registrar(DevolucionDTO dto) {
		Usuario usuario = usuarioValido();
		if (dto == null) {
			throw new ReglaNegocioException("La devolución es obligatoria", HttpStatus.BAD_REQUEST);
		}
		BigDecimal cantidad = mayorQueCero(dto.getCantidad(), "La cantidad");
		String observacion = textoObligatorio(dto.getObservacion());
		Movimiento origen = origenDeEntrega(dto.getIdMovimientoOrigen());

		BigDecimal disponible = origen.getCantidad().subtract(yaDevuelto(origen.getIdMovimiento()));
		if (cantidad.compareTo(disponible) > 0) {
			throw new ReglaNegocioException("De esa línea quedan "
					+ disponible.stripTrailingZeros().toPlainString() + " sin devolver", HttpStatus.CONFLICT);
		}

		Movimiento devolucion = new Movimiento();
		devolucion.setTipo(TipoMovimiento.DEVOLUCION);
		devolucion.setFecha(LocalDate.now());
		devolucion.setProducto(origen.getProducto());
		devolucion.setLote(origen.getLote());
		devolucion.setCantidad(cantidad);
		devolucion.setCostoUnitario(origen.getLote().getCostoUnitario());
		devolucion.setMovimientoOrigen(origen);
		devolucion.setArea(origen.getArea());
		devolucion.setUsuario(usuario);
		devolucion.setObservacion(observacion);
		devolucion.setCreadoEn(LocalDateTime.now());
		Movimiento guardada = movimientoRepository.save(devolucion);

		Integer idBaja = null;
		if (dto.isDescartar()) {
			idBaja = descartar(origen, cantidad, observacion);
		}

		DevolucionResultadoDTO respuesta = new DevolucionResultadoDTO();
		respuesta.setIdMovimiento(guardada.getIdMovimiento());
		respuesta.setIdMovimientoOrigen(origen.getIdMovimiento());
		respuesta.setIdProducto(origen.getProducto().getIdProducto());
		respuesta.setProducto(origen.getProducto().getNombre());
		respuesta.setIdArea(origen.getArea() == null ? null : origen.getArea().getIdArea());
		respuesta.setArea(origen.getArea() == null ? null : origen.getArea().getNombre());
		respuesta.setCantidad(cantidad);
		respuesta.setIdLote(origen.getLote().getIdLote());
		respuesta.setCostoUnitario(origen.getLote().getCostoUnitario());
		respuesta.setFecha(guardada.getFecha());
		respuesta.setUsuario(usuario.getUsuario());
		respuesta.setObservacion(observacion);
		respuesta.setIdMovimientoBaja(idBaja);
		return respuesta;
	}

	/**
	 * El producto ya salió del depósito: primero vuelve a su lote y recién
	 * después se descarta con motivo de daño, en la misma transacción (D38, D39).
	 */
	private Integer descartar(Movimiento origen, BigDecimal cantidad, String observacion) {
		BajaDTO baja = new BajaDTO();
		baja.setIdProducto(origen.getProducto().getIdProducto());
		baja.setIdLote(origen.getLote().getIdLote());
		baja.setCantidad(cantidad);
		baja.setMotivo(MotivoBaja.DANO);
		baja.setObservacion(observacion);
		return bajaService.registrar(baja).getIdMovimiento();
	}

	private Movimiento origenDeEntrega(Integer idMovimientoOrigen) {
		if (idMovimientoOrigen == null) {
			throw new ReglaNegocioException("La línea de entrega es obligatoria", HttpStatus.BAD_REQUEST);
		}
		Movimiento origen = movimientoRepository.findById(idMovimientoOrigen)
				.orElseThrow(() -> new ReglaNegocioException("Esa línea de entrega no existe",
						HttpStatus.BAD_REQUEST));
		if (origen.getTipo() != TipoMovimiento.ENTREGA) {
			throw new ReglaNegocioException("Solo se devuelve lo que salió en una entrega",
					HttpStatus.BAD_REQUEST);
		}
		if (origen.getLote() == null) {
			throw new ReglaNegocioException("Esa línea no tiene lote de origen para devolver",
					HttpStatus.CONFLICT);
		}
		return origen;
	}

	private BigDecimal yaDevuelto(Integer idMovimientoOrigen) {
		return movimientoRepository.sumaDevueltaPorOrigen(TipoMovimiento.DEVOLUCION, List.of(idMovimientoOrigen))
				.stream()
				.map(fila -> (BigDecimal) fila[1])
				.findFirst()
				.orElse(BigDecimal.ZERO);
	}

	private Usuario usuarioValido() {
		Usuario usuario = auditoria.usuarioActual();
		if (usuario == null) {
			throw new ReglaNegocioException("No hay una sesión activa", HttpStatus.FORBIDDEN);
		}
		return usuario;
	}

	private BigDecimal mayorQueCero(BigDecimal valor, String campo) {
		if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
			throw new ReglaNegocioException(campo + " debe ser mayor que cero", HttpStatus.BAD_REQUEST);
		}
		return valor;
	}

	private String textoObligatorio(String texto) {
		if (texto == null || texto.isBlank()) {
			throw new ReglaNegocioException("La devolución necesita una observación", HttpStatus.BAD_REQUEST);
		}
		String limpio = texto.trim().replaceAll("\\s+", " ");
		if (limpio.length() > OBSERVACION_MAXIMA) {
			throw new ReglaNegocioException(
					"La observación no puede superar los " + OBSERVACION_MAXIMA + " caracteres",
					HttpStatus.BAD_REQUEST);
		}
		return limpio;
	}
}
