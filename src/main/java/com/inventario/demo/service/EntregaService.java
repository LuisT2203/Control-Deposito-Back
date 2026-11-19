package com.inventario.demo.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.EntregaDTO;
import com.inventario.demo.Dto.LineaEntregaDTO;
import com.inventario.demo.Dto.LineaEntregaResultadoDTO;
import com.inventario.demo.interfaces.AreaProductoRepository;
import com.inventario.demo.interfaces.AreaRepository;
import com.inventario.demo.interfaces.EntregaRepository;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.PeriodoAreaRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.IEntregaService;
import com.inventario.demo.interfacesService.ILoteService;
import com.inventario.demo.modelo.Area;
import com.inventario.demo.modelo.Entrega;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.LoteConSaldo;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.PeriodoArea;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Entrega de productos del depósito. Una cabecera y muchas líneas: el área de
 * destino vive en cada línea, así seis papeles para seis baños son un solo
 * registro (D42). La cantidad siempre se descuenta de un lote y al costo de ese
 * lote (RN13). Primero se validan todas las líneas y recién después se escribe,
 * en una sola transacción (RN02).
 */
@Service
public class EntregaService implements IEntregaService {

	private static final int RECEPTOR_MAXIMO = 80;
	private static final int OBSERVACION_MAXIMA = 255;

	private final EntregaRepository entregaRepository;
	private final MovimientoRepository movimientoRepository;
	private final ProductoRepository productoRepository;
	private final LoteRepository loteRepository;
	private final AreaRepository areaRepository;
	private final AreaProductoRepository areaProductoRepository;
	private final PeriodoAreaRepository periodoAreaRepository;
	private final ILoteService loteService;
	private final AuditoriaService auditoria;

	public EntregaService(EntregaRepository entregaRepository, MovimientoRepository movimientoRepository,
			ProductoRepository productoRepository, LoteRepository loteRepository, AreaRepository areaRepository,
			AreaProductoRepository areaProductoRepository, PeriodoAreaRepository periodoAreaRepository,
			ILoteService loteService, AuditoriaService auditoria) {
		this.entregaRepository = entregaRepository;
		this.movimientoRepository = movimientoRepository;
		this.productoRepository = productoRepository;
		this.loteRepository = loteRepository;
		this.areaRepository = areaRepository;
		this.areaProductoRepository = areaProductoRepository;
		this.periodoAreaRepository = periodoAreaRepository;
		this.loteService = loteService;
		this.auditoria = auditoria;
	}

	@Override
	@Transactional
	public EntregaDTO registrar(EntregaDTO dto) {
		Usuario usuario = usuarioValido();
		if (dto == null) {
			throw new ReglaNegocioException("La entrega es obligatoria", HttpStatus.BAD_REQUEST);
		}
		String receptor = textoObligatorio(dto.getReceptor(), "El receptor", RECEPTOR_MAXIMO);
		String observacion = textoOpcional(dto.getObservacion());
		if (dto.getLineas() == null || dto.getLineas().isEmpty()) {
			throw new ReglaNegocioException("La entrega necesita al menos una línea", HttpStatus.BAD_REQUEST);
		}

		LocalDate hoy = LocalDate.now();
		List<LineaResuelta> lineas = resolverLineas(dto.getLineas(), hoy);

		Entrega entrega = new Entrega();
		entrega.setFecha(hoy);
		entrega.setReceptor(receptor);
		entrega.setUsuario(usuario);
		entrega.setObservacion(observacion);
		entrega.setCreadoEn(LocalDateTime.now());
		Entrega guardada = entregaRepository.save(entrega);

		List<LineaEntregaResultadoDTO> movimientos = new ArrayList<>();
		for (LineaResuelta linea : lineas) {
			Movimiento movimiento = new Movimiento();
			movimiento.setTipo(TipoMovimiento.ENTREGA);
			movimiento.setFecha(hoy);
			movimiento.setProducto(linea.producto());
			movimiento.setLote(linea.lote());
			movimiento.setCantidad(linea.cantidad());
			movimiento.setCostoUnitario(linea.lote().getCostoUnitario());
			movimiento.setEntrega(guardada);
			movimiento.setArea(linea.area());
			movimiento.setUsuario(usuario);
			movimiento.setObservacion(linea.observacion());
			movimiento.setCreadoEn(LocalDateTime.now());
			movimientos.add(aResultado(movimientoRepository.save(movimiento), linea));
		}

		for (LineaResuelta linea : lineas) {
			if (linea.area() != null) {
				cerrarYReabrir(linea.area(), linea.producto(), hoy, usuario);
			}
		}

		EntregaDTO respuesta = new EntregaDTO();
		respuesta.setIdEntrega(guardada.getIdEntrega());
		respuesta.setFecha(guardada.getFecha());
		respuesta.setUsuario(usuario.getUsuario());
		respuesta.setReceptor(guardada.getReceptor());
		respuesta.setObservacion(guardada.getObservacion());
		respuesta.setCreadoEn(guardada.getCreadoEn());
		respuesta.setMovimientos(movimientos);
		return respuesta;
	}

	/** Valida y resuelve todas las líneas antes de escribir nada. */
	private List<LineaResuelta> resolverLineas(List<LineaEntregaDTO> pedidas, LocalDate hoy) {
		List<LineaResuelta> resueltas = new ArrayList<>();
		Map<Integer, BigDecimal> pedidoPorLote = new HashMap<>();
		Set<String> destinos = new HashSet<>();
		for (LineaEntregaDTO pedida : pedidas) {
			if (pedida == null) {
				throw new ReglaNegocioException("Hay una línea vacía en la entrega", HttpStatus.BAD_REQUEST);
			}
			Producto producto = productoValido(pedida.getIdProducto());
			BigDecimal cantidad = mayorQueCero(pedida.getCantidad(), "La cantidad");
			Area area = areaOpcional(pedida.getIdArea());
			if (area != null) {
				verificarDestino(area, producto, cantidad, destinos);
			}
			Lote lote = loteElegido(producto, pedida.getIdLote(), cantidad, pedidoPorLote, hoy);
			pedidoPorLote.merge(lote.getIdLote(), cantidad, BigDecimal::add);
			resueltas.add(new LineaResuelta(producto, lote, area, cantidad,
					textoOpcional(pedida.getObservacion())));
		}
		return resueltas;
	}

	private void verificarDestino(Area area, Producto producto, BigDecimal cantidad, Set<String> destinos) {
		if (!area.isActivo()) {
			throw new ReglaNegocioException("El área " + area.getNombre() + " está dada de baja",
					HttpStatus.BAD_REQUEST);
		}
		if (!areaProductoRepository.existsByAreaIdAreaAndProductoIdProducto(area.getIdArea(),
				producto.getIdProducto())) {
			throw new ReglaNegocioException(
					"El producto " + producto.getNombre() + " no se controla en " + area.getNombre(),
					HttpStatus.BAD_REQUEST);
		}
		if (producto.isUnaPorArea() && cantidad.compareTo(BigDecimal.ONE) != 0) {
			throw new ReglaNegocioException(
					"A un área se entrega una unidad por vez de " + producto.getNombre(),
					HttpStatus.BAD_REQUEST);
		}
		if (!destinos.add(area.getIdArea() + ":" + producto.getIdProducto())) {
			throw new ReglaNegocioException(
					"Ya hay una línea de " + producto.getNombre() + " para " + area.getNombre(),
					HttpStatus.BAD_REQUEST);
		}
	}

	/**
	 * El lote pedido o, si no viene, el que vence primero con saldo suficiente.
	 * Lo ya pedido en esta misma entrega se descuenta para no repartir dos veces
	 * el mismo saldo (RN02).
	 */
	private Lote loteElegido(Producto producto, Integer idLote, BigDecimal cantidad,
			Map<Integer, BigDecimal> pedidoPorLote, LocalDate hoy) {
		List<LoteConSaldo> disponibles = loteService.disponibles(producto);
		if (idLote != null) {
			for (LoteConSaldo candidato : disponibles) {
				if (candidato.lote().getIdLote().equals(idLote)) {
					return conSaldoSuficiente(candidato, producto, cantidad, pedidoPorLote, hoy);
				}
			}
			Lote lote = loteRepository.findById(idLote)
					.orElseThrow(() -> new ReglaNegocioException("El lote " + idLote + " no existe",
							HttpStatus.BAD_REQUEST));
			if (!lote.getProducto().getIdProducto().equals(producto.getIdProducto())) {
				throw new ReglaNegocioException("El lote " + idLote + " no es de " + producto.getNombre(),
						HttpStatus.BAD_REQUEST);
			}
			throw new ReglaNegocioException("El lote " + idLote + " de " + producto.getNombre() + " no tiene saldo",
					HttpStatus.CONFLICT);
		}

		for (LoteConSaldo candidato : disponibles) {
			if (!estaVencido(candidato, hoy) && alcanza(candidato, cantidad, pedidoPorLote)) {
				return candidato.lote();
			}
		}
		for (LoteConSaldo candidato : disponibles) {
			if (estaVencido(candidato, hoy)) {
				throw vencido(candidato, producto);
			}
		}
		throw new ReglaNegocioException(
				"No hay un lote de " + producto.getNombre() + " con saldo para " + cantidad.toPlainString(),
				HttpStatus.CONFLICT);
	}

	private Lote conSaldoSuficiente(LoteConSaldo candidato, Producto producto, BigDecimal cantidad,
			Map<Integer, BigDecimal> pedidoPorLote, LocalDate hoy) {
		if (estaVencido(candidato, hoy)) {
			throw vencido(candidato, producto);
		}
		if (!alcanza(candidato, cantidad, pedidoPorLote)) {
			BigDecimal queda = candidato.saldo()
					.subtract(pedidoPorLote.getOrDefault(candidato.lote().getIdLote(), BigDecimal.ZERO));
			throw new ReglaNegocioException("El lote " + candidato.lote().getIdLote() + " de "
					+ producto.getNombre() + " tiene " + queda.toPlainString() + " disponible", HttpStatus.CONFLICT);
		}
		return candidato.lote();
	}

	private boolean alcanza(LoteConSaldo candidato, BigDecimal cantidad, Map<Integer, BigDecimal> pedidoPorLote) {
		BigDecimal comprometido = pedidoPorLote.getOrDefault(candidato.lote().getIdLote(), BigDecimal.ZERO);
		return candidato.saldo().subtract(comprometido).compareTo(cantidad) >= 0;
	}

	private boolean estaVencido(LoteConSaldo candidato, LocalDate hoy) {
		LocalDate vence = candidato.lote().getFechaVencimiento();
		return vence != null && vence.isBefore(hoy);
	}

	private ReglaNegocioException vencido(LoteConSaldo candidato, Producto producto) {
		return new ReglaNegocioException("El lote " + candidato.lote().getIdLote() + " de " + producto.getNombre()
				+ " está vencido desde " + candidato.lote().getFechaVencimiento() + ": registrá la baja",
				HttpStatus.BAD_REQUEST);
	}

	/**
	 * La entrega siguiente cierra el período abierto y abre el nuevo con la misma
	 * fecha (D30). Se hace en dos pasos con flush para que la base vea el cierre
	 * antes de la apertura: el índice único no admite dos períodos abiertos.
	 */
	private void cerrarYReabrir(Area area, Producto producto, LocalDate hoy, Usuario usuario) {
		LocalDateTime ahora = LocalDateTime.now();
		periodoAreaRepository
				.findByAreaIdAreaAndProductoIdProductoAndFechaFinIsNull(area.getIdArea(), producto.getIdProducto())
				.ifPresent(abierto -> {
					abierto.setFechaFin(hoy);
					abierto.setActualizadoEn(ahora);
					abierto.setActualizadoPor(usuario);
					periodoAreaRepository.saveAndFlush(abierto);
				});

		PeriodoArea nuevo = new PeriodoArea();
		nuevo.setArea(area);
		nuevo.setProducto(producto);
		nuevo.setFechaInicio(hoy);
		nuevo.setActualizadoEn(ahora);
		nuevo.setActualizadoPor(usuario);
		periodoAreaRepository.save(nuevo);
	}

	private Producto productoValido(Integer idProducto) {
		if (idProducto == null) {
			throw new ReglaNegocioException("El producto es obligatorio", HttpStatus.BAD_REQUEST);
		}
		Producto producto = productoRepository.findById(idProducto)
				.orElseThrow(() -> new ReglaNegocioException("El producto " + idProducto + " no existe",
						HttpStatus.BAD_REQUEST));
		if (!producto.isActivo()) {
			throw new ReglaNegocioException("No se entrega un producto dado de baja: " + producto.getNombre(),
					HttpStatus.CONFLICT);
		}
		return producto;
	}

	private Area areaOpcional(Integer idArea) {
		if (idArea == null) {
			return null;
		}
		return areaRepository.findById(idArea)
				.orElseThrow(() -> new ReglaNegocioException("El área " + idArea + " no existe",
						HttpStatus.BAD_REQUEST));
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

	private String textoObligatorio(String texto, String campo, int maximo) {
		if (texto == null || texto.isBlank()) {
			throw new ReglaNegocioException(campo + " es obligatorio", HttpStatus.BAD_REQUEST);
		}
		return recortar(texto, campo, maximo);
	}

	private String textoOpcional(String texto) {
		if (texto == null || texto.isBlank()) {
			return null;
		}
		return recortar(texto, "La observación", OBSERVACION_MAXIMA);
	}

	private String recortar(String texto, String campo, int maximo) {
		String limpio = texto.trim().replaceAll("\\s+", " ");
		if (limpio.length() > maximo) {
			throw new ReglaNegocioException(campo + " no puede superar los " + maximo + " caracteres",
					HttpStatus.BAD_REQUEST);
		}
		return limpio;
	}

	private LineaEntregaResultadoDTO aResultado(Movimiento movimiento, LineaResuelta linea) {
		LineaEntregaResultadoDTO dto = new LineaEntregaResultadoDTO();
		dto.setIdMovimiento(movimiento.getIdMovimiento());
		dto.setIdProducto(linea.producto().getIdProducto());
		dto.setProducto(linea.producto().getNombre());
		dto.setIdArea(linea.area() == null ? null : linea.area().getIdArea());
		dto.setArea(linea.area() == null ? null : linea.area().getNombre());
		dto.setCantidad(linea.cantidad());
		dto.setIdLote(linea.lote().getIdLote());
		dto.setCostoUnitario(linea.lote().getCostoUnitario());
		dto.setFechaVencimiento(linea.lote().getFechaVencimiento());
		return dto;
	}

	private record LineaResuelta(Producto producto, Lote lote, Area area, BigDecimal cantidad, String observacion) {
	}
}
