package com.inventario.demo.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.AjusteDTO;
import com.inventario.demo.Dto.AjusteResultadoDTO;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.IAjusteService;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Ajuste de inventario (ECUS-07). Es la única forma de corregir una cantidad:
 * el movimiento original queda intacto y el ajuste deja su observación en el
 * kárdex (RN01, RN31). Solo lo registra el ADMIN (RN19).
 */
@Service
public class AjusteService implements IAjusteService {

	private static final int OBSERVACION_MAXIMA = 255;

	private final MovimientoRepository movimientoRepository;
	private final ProductoRepository productoRepository;
	private final LoteRepository loteRepository;
	private final SaldoService saldoService;
	private final AuditoriaService auditoria;

	public AjusteService(MovimientoRepository movimientoRepository, ProductoRepository productoRepository,
			LoteRepository loteRepository, SaldoService saldoService, AuditoriaService auditoria) {
		this.movimientoRepository = movimientoRepository;
		this.productoRepository = productoRepository;
		this.loteRepository = loteRepository;
		this.saldoService = saldoService;
		this.auditoria = auditoria;
	}

	@Override
	@Transactional
	public AjusteResultadoDTO registrar(AjusteDTO dto) {
		Usuario usuario = auditoria.exigirAdmin();
		if (dto == null) {
			throw new ReglaNegocioException("El ajuste es obligatorio", HttpStatus.BAD_REQUEST);
		}
		TipoMovimiento tipo = tipoValido(dto.getTipo());
		Producto producto = productoValido(dto.getIdProducto());
		BigDecimal cantidad = mayorQueCero(dto.getCantidad());
		String observacion = observacionValida(dto.getObservacion());
		Lote lote = loteValido(producto, dto.getIdLote());

		BigDecimal saldoActual = saldoService.saldoDe(producto.getIdProducto());
		if (tipo == TipoMovimiento.AJUSTE_MENOS && lote == null && saldoActual.compareTo(cantidad) < 0) {
			throw new ReglaNegocioException(
					"El ajuste dejaría el saldo de " + producto.getNombre() + " en negativo",
					HttpStatus.CONFLICT);
		}
		if (tipo == TipoMovimiento.AJUSTE_MENOS && lote != null) {
			BigDecimal saldoLote = saldoDelLote(producto, lote);
			if (saldoLote.compareTo(cantidad) < 0) {
				throw new ReglaNegocioException(
						"El lote " + lote.getIdLote() + " tiene "
								+ saldoLote.stripTrailingZeros().toPlainString() + " disponible",
						HttpStatus.CONFLICT);
			}
		}

		Movimiento movimiento = new Movimiento();
		movimiento.setTipo(tipo);
		movimiento.setFecha(LocalDate.now());
		movimiento.setProducto(producto);
		movimiento.setLote(lote);
		movimiento.setCantidad(cantidad);
		movimiento.setCostoUnitario(lote == null ? null : lote.getCostoUnitario());
		movimiento.setUsuario(usuario);
		movimiento.setObservacion(observacion);
		movimiento.setCreadoEn(LocalDateTime.now());
		Movimiento guardado = movimientoRepository.save(movimiento);
		return aResultado(guardado, saldoActual.add(tipo.aplicadoA(cantidad)));
	}

	/**
	 * Un ajuste es una corrección de conteo, no un ingreso ni una entrega. Los
	 * otros cuatro tipos tienen su propio caso de uso.
	 */
	private TipoMovimiento tipoValido(TipoMovimiento tipo) {
		if (tipo != TipoMovimiento.AJUSTE_MAS && tipo != TipoMovimiento.AJUSTE_MENOS) {
			throw new ReglaNegocioException("El ajuste solo puede sumar o restar", HttpStatus.BAD_REQUEST);
		}
		return tipo;
	}

	private Producto productoValido(Integer idProducto) {
		if (idProducto == null) {
			throw new ReglaNegocioException("El producto es obligatorio", HttpStatus.BAD_REQUEST);
		}
		Producto producto = productoRepository.findById(idProducto)
				.orElseThrow(() -> new ReglaNegocioException("El producto " + idProducto + " no existe",
						HttpStatus.BAD_REQUEST));
		if (!producto.isActivo()) {
			throw new ReglaNegocioException("El producto está dado de baja", HttpStatus.CONFLICT);
		}
		return producto;
	}

	/**
	 * Si el producto tiene lotes, el ajuste se aplica a uno de ellos: así el
	 * saldo del lote sigue sumando el saldo del producto y la entrega no se
	 * queda sin de dónde sacar. Un producto sin lotes se ajusta en su total.
	 */
	private Lote loteValido(Producto producto, Integer idLote) {
		List<Lote> lotes = loteRepository
				.findByProductoIdProductoOrderByFechaVencimientoAscIdLoteAsc(producto.getIdProducto());
		if (idLote == null) {
			if (!lotes.isEmpty()) {
				throw new ReglaNegocioException("Elegí el lote al que se aplica el ajuste",
						HttpStatus.BAD_REQUEST);
			}
			return null;
		}
		Lote lote = lotes.stream().filter(candidato -> candidato.getIdLote().equals(idLote)).findFirst()
				.orElseThrow(() -> new ReglaNegocioException(
						"El lote " + idLote + " no es de " + producto.getNombre(), HttpStatus.BAD_REQUEST));
		return lote;
	}

	private BigDecimal saldoDelLote(Producto producto, Lote lote) {
		Map<Integer, BigDecimal> saldos = saldoService.saldosPorLote(producto.getIdProducto());
		return saldos.getOrDefault(lote.getIdLote(), BigDecimal.ZERO);
	}

	private BigDecimal mayorQueCero(BigDecimal cantidad) {
		if (cantidad == null || cantidad.compareTo(BigDecimal.ZERO) <= 0) {
			throw new ReglaNegocioException("La cantidad debe ser mayor que cero", HttpStatus.BAD_REQUEST);
		}
		return cantidad;
	}

	private String observacionValida(String observacion) {
		if (observacion == null || observacion.isBlank()) {
			throw new ReglaNegocioException("El ajuste necesita una observación", HttpStatus.BAD_REQUEST);
		}
		String limpia = observacion.trim().replaceAll("\\s+", " ");
		if (limpia.length() > OBSERVACION_MAXIMA) {
			throw new ReglaNegocioException(
					"La observación no puede superar los " + OBSERVACION_MAXIMA + " caracteres",
					HttpStatus.BAD_REQUEST);
		}
		return limpia;
	}

	private AjusteResultadoDTO aResultado(Movimiento movimiento, BigDecimal saldoDespues) {
		AjusteResultadoDTO dto = new AjusteResultadoDTO();
		dto.setIdMovimiento(movimiento.getIdMovimiento());
		dto.setIdProducto(movimiento.getProducto().getIdProducto());
		dto.setProducto(movimiento.getProducto().getNombre());
		dto.setIdLote(movimiento.getLote() == null ? null : movimiento.getLote().getIdLote());
		dto.setCantidad(movimiento.getCantidad());
		dto.setCostoUnitario(movimiento.getCostoUnitario());
		dto.setTipo(movimiento.getTipo());
		dto.setSaldoDespues(saldoDespues);
		dto.setFecha(movimiento.getFecha());
		dto.setUsuario(movimiento.getUsuario().getUsuario());
		dto.setObservacion(movimiento.getObservacion());
		return dto;
	}
}
