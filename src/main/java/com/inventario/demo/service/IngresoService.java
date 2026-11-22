package com.inventario.demo.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.IngresoDTO;
import com.inventario.demo.Dto.LineaIngresoDTO;
import com.inventario.demo.Dto.LoteDTO;
import com.inventario.demo.interfaces.IngresoRepository;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.IIngresoService;
import com.inventario.demo.modelo.Ingreso;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ModeloNotFoundException;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Ingreso al depósito. Solo lo registra el ADMIN con el costo de la factura
 * (RN21, D36). Cada línea crea un lote (RN15) y un movimiento de ingreso; la
 * fecha la pone el sistema (RN32).
 */
@Service
public class IngresoService implements IIngresoService {

	private static final int OBSERVACION_MAXIMA = 255;

	private final IngresoRepository ingresoRepository;
	private final LoteRepository loteRepository;
	private final MovimientoRepository movimientoRepository;
	private final ProductoRepository productoRepository;
	private final AuditoriaService auditoria;

	public IngresoService(IngresoRepository ingresoRepository, LoteRepository loteRepository,
			MovimientoRepository movimientoRepository, ProductoRepository productoRepository,
			AuditoriaService auditoria) {
		this.ingresoRepository = ingresoRepository;
		this.loteRepository = loteRepository;
		this.movimientoRepository = movimientoRepository;
		this.productoRepository = productoRepository;
		this.auditoria = auditoria;
	}

	@Override
	@Transactional
	public IngresoDTO registrar(IngresoDTO dto) {
		Usuario usuario = auditoria.exigirAdmin();
		if (dto.getLineas() == null || dto.getLineas().isEmpty()) {
			throw new ReglaNegocioException("El ingreso necesita al menos una línea", HttpStatus.BAD_REQUEST);
		}
		List<LineaResuelta> lineas = dto.getLineas().stream().map(this::resolver).toList();

		LocalDate hoy = LocalDate.now();
		Ingreso ingreso = new Ingreso();
		ingreso.setFecha(hoy);
		ingreso.setUsuario(usuario);
		ingreso.setObservacion(textoOpcional(dto.getObservacion()));
		ingreso.setEsInicial(false);
		ingreso.setCreadoEn(LocalDateTime.now());
		Ingreso guardado = ingresoRepository.save(ingreso);

		List<LoteDTO> lotes = new ArrayList<>();
		for (LineaResuelta linea : lineas) {
			Lote lote = new Lote();
			lote.setProducto(linea.producto());
			lote.setIngreso(guardado);
			lote.setCostoUnitario(linea.costoUnitario());
			lote.setFechaVencimiento(linea.fechaVencimiento());
			lote.setCantidadInicial(linea.cantidad());
			Lote loteGuardado = loteRepository.save(lote);

			Movimiento movimiento = new Movimiento();
			movimiento.setTipo(TipoMovimiento.INGRESO);
			movimiento.setFecha(hoy);
			movimiento.setProducto(linea.producto());
			movimiento.setLote(loteGuardado);
			movimiento.setCantidad(linea.cantidad());
			movimiento.setCostoUnitario(linea.costoUnitario());
			movimiento.setUsuario(usuario);
			movimiento.setObservacion(linea.observacion());
			movimiento.setCreadoEn(LocalDateTime.now());
			movimientoRepository.save(movimiento);

			lotes.add(aLoteDto(loteGuardado, linea.producto(), linea.cantidad()));
		}

		IngresoDTO respuesta = new IngresoDTO();
		respuesta.setIdIngreso(guardado.getIdIngreso());
		respuesta.setFecha(guardado.getFecha());
		respuesta.setUsuario(usuario.getUsuario());
		respuesta.setObservacion(guardado.getObservacion());
		respuesta.setEsInicial(guardado.isEsInicial());
		respuesta.setCreadoEn(guardado.getCreadoEn());
		respuesta.setLotes(lotes);
		return respuesta;
	}

	@Override
	@Transactional(readOnly = true)
	public IngresoDTO detalle(Integer id) {
		Ingreso ingreso = ingresoRepository.findById(id)
				.orElseThrow(() -> new ModeloNotFoundException("Ingreso no encontrado"));
		List<LoteDTO> lotes = loteRepository.findByIngresoIdIngresoOrderByIdLoteAsc(id).stream()
				.map(lote -> aLoteDto(lote, lote.getProducto(), lote.getCantidadInicial()))
				.toList();
		IngresoDTO dto = new IngresoDTO();
		dto.setIdIngreso(ingreso.getIdIngreso());
		dto.setFecha(ingreso.getFecha());
		dto.setUsuario(ingreso.getUsuario().getUsuario());
		dto.setObservacion(ingreso.getObservacion());
		dto.setEsInicial(ingreso.isEsInicial());
		dto.setCreadoEn(ingreso.getCreadoEn());
		dto.setLotes(lotes);
		return dto;
	}

	/** Valida y resuelve una línea antes de escribir nada. */
	private LineaResuelta resolver(LineaIngresoDTO linea) {
		if (linea == null) {
			throw new ReglaNegocioException("Hay una línea vacía en el ingreso", HttpStatus.BAD_REQUEST);
		}
		Producto producto = productoValido(linea.getIdProducto());
		BigDecimal cantidad = mayorQueCero(linea.getCantidad(), "La cantidad");
		BigDecimal costo = mayorQueCero(linea.getCostoUnitario(), "El costo unitario");
		if (producto.isControlaVencimiento() && linea.getFechaVencimiento() == null) {
			throw new ReglaNegocioException(
					"El producto " + producto.getNombre() + " se controla por vencimiento: indicá la fecha",
					HttpStatus.BAD_REQUEST);
		}
		return new LineaResuelta(producto, cantidad, costo, linea.getFechaVencimiento(),
				textoOpcional(linea.getObservacion()));
	}

	private record LineaResuelta(Producto producto, BigDecimal cantidad, BigDecimal costoUnitario,
			LocalDate fechaVencimiento, String observacion) {
	}

	private Producto productoValido(Integer idProducto) {
		if (idProducto == null) {
			throw new ReglaNegocioException("El producto es obligatorio", HttpStatus.BAD_REQUEST);
		}
		Producto producto = productoRepository.findById(idProducto)
				.orElseThrow(() -> new ReglaNegocioException("El producto " + idProducto + " no existe",
						HttpStatus.BAD_REQUEST));
		if (!producto.isActivo()) {
			throw new ReglaNegocioException("No se puede ingresar un producto dado de baja: " + producto.getNombre(),
					HttpStatus.CONFLICT);
		}
		return producto;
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

	private LoteDTO aLoteDto(Lote lote, Producto producto, BigDecimal cantidad) {
		LoteDTO dto = new LoteDTO();
		dto.setIdLote(lote.getIdLote());
		dto.setIdProducto(producto.getIdProducto());
		dto.setProducto(producto.getNombre());
		dto.setCantidad(cantidad);
		dto.setCostoUnitario(lote.getCostoUnitario());
		dto.setFechaVencimiento(lote.getFechaVencimiento());
		return dto;
	}
}
