package com.inventario.demo.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.BajaDTO;
import com.inventario.demo.Dto.BajaResultadoDTO;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.IBajaService;
import com.inventario.demo.interfacesService.ILoteService;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.LoteConSaldo;
import com.inventario.demo.modelo.MotivoBaja;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Baja de stock con motivo. Una baja nunca sube el saldo y nunca se edita: si
 * se cargó mal, se corrige con un ajuste (RN01, RN31). El lote es el que aporta
 * el costo (RN13) y, si no se elige, se descuenta del que vence primero.
 */
@Service
public class BajaService implements IBajaService {

	private static final int OBSERVACION_MAXIMA = 255;

	private final MovimientoRepository movimientoRepository;
	private final ProductoRepository productoRepository;
	private final LoteRepository loteRepository;
	private final ILoteService loteService;
	private final AuditoriaService auditoria;

	public BajaService(MovimientoRepository movimientoRepository, ProductoRepository productoRepository,
			LoteRepository loteRepository, ILoteService loteService, AuditoriaService auditoria) {
		this.movimientoRepository = movimientoRepository;
		this.productoRepository = productoRepository;
		this.loteRepository = loteRepository;
		this.loteService = loteService;
		this.auditoria = auditoria;
	}

	@Override
	@Transactional
	public BajaResultadoDTO registrar(BajaDTO dto) {
		Usuario usuario = usuarioValido();
		if (dto == null) {
			throw new ReglaNegocioException("La baja es obligatoria", HttpStatus.BAD_REQUEST);
		}
		if (dto.getMotivo() == null) {
			throw new ReglaNegocioException("El motivo de la baja es obligatorio", HttpStatus.BAD_REQUEST);
		}
		Producto producto = productoValido(dto.getIdProducto());
		BigDecimal cantidad = mayorQueCero(dto.getCantidad(), "La cantidad");
		String observacion = textoOpcional(dto.getObservacion());
		if (dto.getMotivo() == MotivoBaja.PRODUCTO_TERMINADO) {
			validarProductoTerminado(producto, cantidad);
		}

		LoteConSaldo lote = loteConSaldo(producto, dto.getIdLote(), cantidad);

		Movimiento movimiento = new Movimiento();
		movimiento.setTipo(TipoMovimiento.BAJA);
		movimiento.setMotivo(dto.getMotivo());
		movimiento.setFecha(LocalDate.now());
		movimiento.setProducto(producto);
		movimiento.setLote(lote.lote());
		movimiento.setCantidad(cantidad);
		movimiento.setCostoUnitario(lote.lote().getCostoUnitario());
		movimiento.setUsuario(usuario);
		movimiento.setObservacion(observacion);
		movimiento.setCreadoEn(LocalDateTime.now());
		return aResultado(movimientoRepository.save(movimiento));
	}

	/**
	 * El producto terminado descuenta el envase que se acaba de terminar (RN18). Solo
	 * aplica a los productos marcados en su ficha y descuenta una sola unidad.
	 */
	private void validarProductoTerminado(Producto producto, BigDecimal cantidad) {
		if (!producto.isDescuentaAlTerminar()) {
			throw new ReglaNegocioException(
					producto.getNombre() + " no se descuenta al terminar el envase",
					HttpStatus.BAD_REQUEST);
		}
		if (cantidad.compareTo(BigDecimal.ONE) != 0) {
			throw new ReglaNegocioException("El producto terminado descuenta una unidad",
					HttpStatus.BAD_REQUEST);
		}
	}

	private LoteConSaldo loteConSaldo(Producto producto, Integer idLote, BigDecimal cantidad) {
		List<LoteConSaldo> disponibles = loteService.disponibles(producto);
		if (idLote == null) {
			return disponibles.stream()
					.filter(disponible -> disponible.saldo().compareTo(cantidad) >= 0)
					.findFirst()
					.orElseThrow(() -> new ReglaNegocioException(
							"No hay saldo suficiente de " + producto.getNombre(), HttpStatus.CONFLICT));
		}
		Lote lote = loteRepository.findById(idLote)
				.orElseThrow(() -> new ReglaNegocioException("El lote " + idLote + " no existe",
						HttpStatus.BAD_REQUEST));
		if (!lote.getProducto().getIdProducto().equals(producto.getIdProducto())) {
			throw new ReglaNegocioException("El lote " + idLote + " no es de " + producto.getNombre(),
					HttpStatus.BAD_REQUEST);
		}
		BigDecimal saldo = disponibles.stream()
				.filter(disponible -> disponible.lote().getIdLote().equals(idLote))
				.map(LoteConSaldo::saldo)
				.findFirst()
				.orElse(BigDecimal.ZERO);
		if (saldo.compareTo(cantidad) < 0) {
			throw new ReglaNegocioException(
					"El lote " + idLote + " tiene " + saldo.stripTrailingZeros().toPlainString() + " disponible",
					HttpStatus.CONFLICT);
		}
		return new LoteConSaldo(lote, saldo);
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

	private String textoOpcional(String texto) {
		if (texto == null || texto.isBlank()) {
			return null;
		}
		String limpio = texto.trim().replaceAll("\\s+", " ");
		if (limpio.length() > OBSERVACION_MAXIMA) {
			throw new ReglaNegocioException(
					"La observación no puede superar los " + OBSERVACION_MAXIMA + " caracteres",
					HttpStatus.BAD_REQUEST);
		}
		return limpio;
	}

	private BajaResultadoDTO aResultado(Movimiento movimiento) {
		BajaResultadoDTO dto = new BajaResultadoDTO();
		dto.setIdMovimiento(movimiento.getIdMovimiento());
		dto.setIdProducto(movimiento.getProducto().getIdProducto());
		dto.setProducto(movimiento.getProducto().getNombre());
		dto.setIdLote(movimiento.getLote().getIdLote());
		dto.setCantidad(movimiento.getCantidad());
		dto.setCostoUnitario(movimiento.getCostoUnitario());
		dto.setMotivo(movimiento.getMotivo());
		dto.setFecha(movimiento.getFecha());
		dto.setUsuario(movimiento.getUsuario().getUsuario());
		dto.setObservacion(movimiento.getObservacion());
		return dto;
	}
}
