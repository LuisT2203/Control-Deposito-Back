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
import com.inventario.demo.Dto.EntregaResumenDTO;
import com.inventario.demo.Dto.LineaEntregaDTO;
import com.inventario.demo.Dto.LineaEntregaResultadoDTO;
import com.inventario.demo.Dto.TotalEntregaDTO;
import com.inventario.demo.interfaces.AreaProductoRepository;
import com.inventario.demo.interfaces.AreaRepository;
import com.inventario.demo.interfaces.EntregaRepository;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.PeriodoAreaRepository;
import com.inventario.demo.interfaces.PersonaRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.IEntregaService;
import com.inventario.demo.interfacesService.ILoteService;
import com.inventario.demo.modelo.Area;
import com.inventario.demo.modelo.Entrega;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.LoteConSaldo;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.PeriodoArea;
import com.inventario.demo.modelo.Persona;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.TipoEntrega;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ModeloNotFoundException;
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

	private static final int OBSERVACION_MAXIMA = 255;

	private final EntregaRepository entregaRepository;
	private final MovimientoRepository movimientoRepository;
	private final ProductoRepository productoRepository;
	private final LoteRepository loteRepository;
	private final AreaRepository areaRepository;
	private final AreaProductoRepository areaProductoRepository;
	private final PeriodoAreaRepository periodoAreaRepository;
	private final PersonaRepository personaRepository;
	private final ILoteService loteService;
	private final AuditoriaService auditoria;

	public EntregaService(EntregaRepository entregaRepository, MovimientoRepository movimientoRepository,
			ProductoRepository productoRepository, LoteRepository loteRepository, AreaRepository areaRepository,
			AreaProductoRepository areaProductoRepository, PeriodoAreaRepository periodoAreaRepository,
			PersonaRepository personaRepository, ILoteService loteService, AuditoriaService auditoria) {
		this.entregaRepository = entregaRepository;
		this.movimientoRepository = movimientoRepository;
		this.productoRepository = productoRepository;
		this.loteRepository = loteRepository;
		this.areaRepository = areaRepository;
		this.areaProductoRepository = areaProductoRepository;
		this.periodoAreaRepository = periodoAreaRepository;
		this.personaRepository = personaRepository;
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
		String observacion = textoOpcional(dto.getObservacion());
		if (dto.getLineas() == null || dto.getLineas().isEmpty()) {
			throw new ReglaNegocioException("La entrega necesita al menos una línea", HttpStatus.BAD_REQUEST);
		}

		Persona persona = personaQueRecibe(dto.getIdPersona());
		TipoEntrega tipo = tipoValido(dto.getTipo());
		LocalDate hoy = LocalDate.now();
		List<LineaResuelta> lineas = resolverLineas(dto.getLineas(), hoy, tipo);
		if (!dto.isConfirmarRepeticion()) {
			avisarSiSeRepite(lineas);
		}

		Entrega entrega = new Entrega();
		entrega.setTipo(tipo);
		entrega.setFecha(hoy);
		entrega.setPersona(persona);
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
			movimientos.add(aResultado(movimientoRepository.save(movimiento)));
		}

		for (LineaResuelta linea : lineas) {
			if (linea.area() != null) {
				cerrarYReabrir(linea.area(), linea.producto(), hoy, usuario);
			}
		}

		EntregaDTO respuesta = new EntregaDTO();
		respuesta.setIdEntrega(guardada.getIdEntrega());
		respuesta.setTipo(tipo);
		respuesta.setFecha(guardada.getFecha());
		respuesta.setUsuario(usuario.getUsuario());
		respuesta.setIdPersona(persona.getIdPersona());
		respuesta.setReceptor(persona.getNombre());
		respuesta.setObservacion(guardada.getObservacion());
		respuesta.setCreadoEn(guardada.getCreadoEn());
		respuesta.setMovimientos(movimientos);
		return respuesta;
	}

	@Override
	@Transactional(readOnly = true)
	public List<EntregaResumenDTO> listar(LocalDate desde, LocalDate hasta, TipoEntrega tipo, Integer idPersona,
			Integer idArea, Integer idProducto) {
		Rango rango = rango(desde, hasta);
		List<Entrega> entregas = entregaRepository.buscar(rango.desde(), rango.hasta(), tipo, idPersona, idArea,
				idProducto);
		if (entregas.isEmpty()) {
			return List.of();
		}
		Map<Integer, Object[]> resumen = new HashMap<>();
		for (Object[] fila : movimientoRepository
				.resumenDeEntregas(entregas.stream().map(Entrega::getIdEntrega).toList())) {
			resumen.put((Integer) fila[0], fila);
		}
		return entregas.stream().map(entrega -> {
			Object[] fila = resumen.get(entrega.getIdEntrega());
			EntregaResumenDTO dto = new EntregaResumenDTO();
			dto.setIdEntrega(entrega.getIdEntrega());
			dto.setTipo(entrega.getTipo());
			dto.setFecha(entrega.getFecha());
			dto.setIdPersona(entrega.getPersona().getIdPersona());
			dto.setReceptor(entrega.getPersona().getNombre());
			dto.setUsuario(entrega.getUsuario().getUsuario());
			dto.setObservacion(entrega.getObservacion());
			if (fila != null) {
				long lineas = ((Number) fila[1]).longValue();
				long areas = ((Number) fila[2]).longValue();
				long sinArea = fila[3] == null ? 0 : ((Number) fila[3]).longValue();
				dto.setCantidadLineas(lineas);
				dto.setCantidadDestinos(areas + (sinArea > 0 ? 1 : 0));
				dto.setTotal(fila[4] == null ? java.math.BigDecimal.ZERO : (java.math.BigDecimal) fila[4]);
			} else {
				dto.setTotal(java.math.BigDecimal.ZERO);
			}
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<TotalEntregaDTO> totales(LocalDate desde, LocalDate hasta, TipoEntrega tipo, Integer idPersona,
			Integer idArea, Integer idProducto) {
		Rango rango = rango(desde, hasta);
		return movimientoRepository.totalesDeEntregas(rango.desde(), rango.hasta(), tipo, idPersona, idArea, idProducto)
				.stream().map(fila -> {
					TotalEntregaDTO dto = new TotalEntregaDTO();
					dto.setIdProducto((Integer) fila[0]);
					dto.setProducto((String) fila[1]);
					dto.setUnidad((UnidadMedida) fila[2]);
					dto.setCantidad((BigDecimal) fila[3]);
					dto.setCosto(fila[4] == null ? BigDecimal.ZERO : (BigDecimal) fila[4]);
					return dto;
				}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public EntregaDTO detalle(Integer id) {
		Entrega entrega = entregaRepository.findById(id)
				.orElseThrow(() -> new ModeloNotFoundException("Entrega no encontrada"));
		List<Movimiento> movimientos = movimientoRepository.deLaEntrega(id);
		Map<Integer, BigDecimal> devuelto = devueltoPorLinea(movimientos);
		List<LineaEntregaResultadoDTO> lineas = movimientos.stream()
				.map(movimiento -> {
					LineaEntregaResultadoDTO dto = aResultado(movimiento);
					BigDecimal devuelta = devuelto.getOrDefault(movimiento.getIdMovimiento(), BigDecimal.ZERO);
					dto.setCantidadDevuelta(devuelta);
					dto.setCantidadDisponible(movimiento.getCantidad().subtract(devuelta));
					return dto;
				})
				.toList();
		EntregaDTO dto = new EntregaDTO();
		dto.setIdEntrega(entrega.getIdEntrega());
		dto.setTipo(entrega.getTipo());
		dto.setFecha(entrega.getFecha());
		dto.setUsuario(entrega.getUsuario().getUsuario());
		dto.setIdPersona(entrega.getPersona().getIdPersona());
		dto.setReceptor(entrega.getPersona().getNombre());
		dto.setObservacion(entrega.getObservacion());
		dto.setCreadoEn(entrega.getCreadoEn());
		dto.setMovimientos(lineas);
		return dto;
	}

	/**
	 * Lo ya devuelto de cada línea de esta entrega, en una sola consulta, para que
	 * la pantalla sepa cuánto queda por devolver sin pedir línea por línea.
	 */
	private Map<Integer, BigDecimal> devueltoPorLinea(List<Movimiento> movimientos) {
		List<Integer> ids = movimientos.stream().map(Movimiento::getIdMovimiento).toList();
		if (ids.isEmpty()) {
			return Map.of();
		}
		Map<Integer, BigDecimal> devuelto = new HashMap<>();
		for (Object[] fila : movimientoRepository
				.sumaDevueltaPorOrigen(TipoMovimiento.DEVOLUCION, ids)) {
			devuelto.put((Integer) fila[0], (BigDecimal) fila[1]);
		}
		return devuelto;
	}

	/**
	 * Si ya se entregó el mismo producto a la misma área hace menos de 24 horas,
	 * la operación se frena pidiendo confirmación: cerrar y abrir un período el
	 * mismo día es posible, pero casi siempre es un error de carga.
	 */
	private void avisarSiSeRepite(List<LineaResuelta> lineas) {
		LocalDateTime ahora = LocalDateTime.now();
		for (LineaResuelta linea : lineas) {
			if (linea.area() == null) {
				continue;
			}
			LocalDateTime ultima = movimientoRepository.ultimaEntregaEn(linea.area().getIdArea(),
					linea.producto().getIdProducto());
			if (ultima != null && ultima.isAfter(ahora.minusHours(24))) {
				throw new ReglaNegocioException("Ya se entregó " + linea.producto().getNombre() + " a "
						+ linea.area().getNombre() + " hace menos de 24 horas. Confirmá la entrega igual.",
						HttpStatus.CONFLICT);
			}
		}
	}

	@Override
	@Transactional(readOnly = true)
	public LocalDateTime ultimaEntrega(Integer idArea, Integer idProducto) {
		if (idArea == null || idProducto == null) {
			return null;
		}
		return movimientoRepository.ultimaEntregaEn(idArea, idProducto);
	}

	/** Valida y resuelve todas las líneas antes de escribir nada. */
	private List<LineaResuelta> resolverLineas(List<LineaEntregaDTO> pedidas, LocalDate hoy, TipoEntrega tipo) {		List<LineaResuelta> resueltas = new ArrayList<>();
		Map<Integer, BigDecimal> pedidoPorLote = new HashMap<>();
		Set<String> destinos = new HashSet<>();
		for (LineaEntregaDTO pedida : pedidas) {
			if (pedida == null) {
				throw new ReglaNegocioException("Hay una línea vacía en la entrega", HttpStatus.BAD_REQUEST);
			}
			Producto producto = productoValido(pedida.getIdProducto());
			BigDecimal cantidad = mayorQueCero(pedida.getCantidad(), "La cantidad");
			Area area = tipo == TipoEntrega.PERSONAL ? sinArea(pedida.getIdArea())
					: areaOpcional(pedida.getIdArea());
			if (tipo == TipoEntrega.AREA && area == null) {
				throw new ReglaNegocioException("Una entrega de área necesita el área en cada línea",
						HttpStatus.BAD_REQUEST);
			}
			if (tipo == TipoEntrega.PERSONAL && producto.isUnaPorArea()) {
				throw new ReglaNegocioException(
						producto.getNombre() + " se entrega por área, no al personal", HttpStatus.BAD_REQUEST);
			}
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

	/** Una entrega al personal no admite destino en ninguna línea (D45, RN37). */
	private Area sinArea(Integer idArea) {
		if (idArea != null) {
			throw new ReglaNegocioException("Una entrega al personal no lleva área de destino",
					HttpStatus.BAD_REQUEST);
		}
		return null;
	}

	private TipoEntrega tipoValido(TipoEntrega tipo) {
		if (tipo == null) {
			throw new ReglaNegocioException("Elegí si la entrega es de área o al personal",
					HttpStatus.BAD_REQUEST);
		}
		return tipo;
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

	/**
	 * Sin fechas se toma el mes en curso, que es el uso real: «qué se le entregó
	 * a Consuelo este mes». Un rango al revés es un error de entrada.
	 */
	private Rango rango(LocalDate desde, LocalDate hasta) {
		LocalDate hoy = LocalDate.now();
		LocalDate inicio = desde != null ? desde : hoy.withDayOfMonth(1);
		LocalDate fin = hasta != null ? hasta : hoy;
		if (inicio.isAfter(fin)) {
			throw new ReglaNegocioException("El rango de fechas está al revés", HttpStatus.BAD_REQUEST);
		}
		return new Rango(inicio, fin);
	}

	/** Quien recibe sale del catálogo y tiene que estar activo (RN03, D43). */
	private Persona personaQueRecibe(Integer idPersona) {
		if (idPersona == null) {
			throw new ReglaNegocioException("Elegí quién recibe la entrega", HttpStatus.BAD_REQUEST);
		}
		Persona persona = personaRepository.findById(idPersona)
				.orElseThrow(() -> new ReglaNegocioException("Esa persona no está disponible para recibir",
						HttpStatus.BAD_REQUEST));
		if (!persona.isActivo()) {
			throw new ReglaNegocioException("Esa persona no está disponible para recibir",
					HttpStatus.CONFLICT);
		}
		return persona;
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

	private LineaEntregaResultadoDTO aResultado(Movimiento movimiento) {
		LineaEntregaResultadoDTO dto = new LineaEntregaResultadoDTO();
		dto.setIdMovimiento(movimiento.getIdMovimiento());
		dto.setIdProducto(movimiento.getProducto().getIdProducto());
		dto.setProducto(movimiento.getProducto().getNombre());
		dto.setIdArea(movimiento.getArea() == null ? null : movimiento.getArea().getIdArea());
		dto.setArea(movimiento.getArea() == null ? null : movimiento.getArea().getNombre());
		dto.setCantidad(movimiento.getCantidad());
		dto.setIdLote(movimiento.getLote().getIdLote());
		dto.setCostoUnitario(movimiento.getCostoUnitario());
		dto.setFechaVencimiento(movimiento.getLote().getFechaVencimiento());
		return dto;
	}

	private record LineaResuelta(Producto producto, Lote lote, Area area, BigDecimal cantidad, String observacion) {
	}

	private record Rango(LocalDate desde, LocalDate hasta) {
	}
}
