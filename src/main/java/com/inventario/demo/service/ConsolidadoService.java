package com.inventario.demo.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.ConsolidadoAreaDTO;
import com.inventario.demo.Dto.ConsolidadoDTO;
import com.inventario.demo.Dto.ConsolidadoProductoDTO;
import com.inventario.demo.interfaces.AreaRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.PeriodoAreaRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.IConsolidadoService;
import com.inventario.demo.modelo.Area;
import com.inventario.demo.modelo.PeriodoArea;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Consolidado mensual (ECUS-13). Todo se agrega de los movimientos: entregado
 * y devuelto por producto, costo con el lote de cada entrega (RN13), cantidad
 * y días promedio por área (D48), y la comparación con el mes anterior. Nada
 * se guarda.
 */
@Service
public class ConsolidadoService implements IConsolidadoService {

	private static final List<TipoMovimiento> MOVIMIENTOS_DE_CONSUMO = List.of(TipoMovimiento.ENTREGA,
			TipoMovimiento.DEVOLUCION);

	private final MovimientoRepository movimientoRepository;
	private final ProductoRepository productoRepository;
	private final AreaRepository areaRepository;
	private final PeriodoAreaRepository periodoAreaRepository;
	private final AuditoriaService auditoria;

	public ConsolidadoService(MovimientoRepository movimientoRepository, ProductoRepository productoRepository,
			AreaRepository areaRepository, PeriodoAreaRepository periodoAreaRepository,
			AuditoriaService auditoria) {
		this.movimientoRepository = movimientoRepository;
		this.productoRepository = productoRepository;
		this.areaRepository = areaRepository;
		this.periodoAreaRepository = periodoAreaRepository;
		this.auditoria = auditoria;
	}

	@Override
	@Transactional(readOnly = true)
	public ConsolidadoDTO consolidado(String mesTexto) {
		auditoria.exigirAdmin();
		YearMonth mes = mesValido(mesTexto);
		LocalDate desde = mes.atDay(1);
		LocalDate hasta = mes.atEndOfMonth();
		YearMonth anterior = mes.minusMonths(1);
		LocalDate desdeAnterior = anterior.atDay(1);
		LocalDate hastaAnterior = anterior.atEndOfMonth();

		Map<Integer, Acumulado> actual = porProducto(desde, hasta);
		Map<Integer, Acumulado> previo = porProducto(desdeAnterior, hastaAnterior);
		Map<Integer, Producto> productos = productosPorId();

		ConsolidadoDTO dto = new ConsolidadoDTO();
		dto.setMes(mes.toString());
		dto.setDesde(desde);
		dto.setHasta(hasta);
		dto.setProductos(productos(actual, previo, productos));
		dto.setAreas(areas(desde, hasta));
		dto.setTotalEntregado(sumar(actual.values(), Acumulado::getEntregado));
		dto.setTotalDevuelto(sumar(actual.values(), Acumulado::getDevuelto));
		dto.setTotalNeto(dto.getTotalEntregado().subtract(dto.getTotalDevuelto()));
		dto.setTotalGasto(sumar(actual.values(), Acumulado::getCosto));
		dto.setTotalNetoMesAnterior(
				sumar(previo.values(), Acumulado::getEntregado).subtract(sumar(previo.values(), Acumulado::getDevuelto)));
		dto.setTotalGastoMesAnterior(sumar(previo.values(), Acumulado::getCosto));
		dto.setEntregas((int) movimientoRepository.entregasEntre(desde, hasta));
		return dto;
	}

	private List<ConsolidadoProductoDTO> productos(Map<Integer, Acumulado> actual,
			Map<Integer, Acumulado> previo, Map<Integer, Producto> productos) {
		// Solo los productos con movimiento en el mes: los de solo el mes
		// anterior no llenan la tabla con ceros.
		TreeSet<Integer> ids = new TreeSet<>(actual.keySet());
		return ids.stream()
				.map(id -> filaProducto(id, actual.get(id), previo.get(id), productos.get(id)))
				.filter(Objects::nonNull)
				.sorted(Comparator.comparing(ConsolidadoProductoDTO::getProducto,
						String.CASE_INSENSITIVE_ORDER))
				.toList();
	}

	private ConsolidadoProductoDTO filaProducto(Integer id, Acumulado actual, Acumulado previo,
			Producto producto) {
		if (producto == null) {
			return null;
		}
		Acumulado delMes = actual == null ? new Acumulado() : actual;
		Acumulado anterior = previo == null ? new Acumulado() : previo;

		BigDecimal neto = delMes.neto();
		BigDecimal netoAnterior = anterior.neto();
		BigDecimal variacion = neto.subtract(netoAnterior);

		ConsolidadoProductoDTO dto = new ConsolidadoProductoDTO();
		dto.setIdProducto(id);
		dto.setProducto(producto.getNombre());
		dto.setUnidad(producto.getUnidad());
		dto.setEntregado(delMes.getEntregado());
		dto.setDevuelto(delMes.getDevuelto());
		dto.setNeto(neto);
		dto.setCosto(delMes.getCosto());
		dto.setNetoMesAnterior(netoAnterior);
		dto.setVariacion(variacion);
		dto.setVariacionPorcentaje(netoAnterior.compareTo(BigDecimal.ZERO) > 0
				? variacion.multiply(BigDecimal.valueOf(100)).divide(netoAnterior, 1, RoundingMode.HALF_UP)
				: null);
		return dto;
	}

	private List<ConsolidadoAreaDTO> areas(LocalDate desde, LocalDate hasta) {
		Map<Integer, Area> areas = areaRepository.findAll().stream()
				.collect(Collectors.toMap(Area::getIdArea, Function.identity()));
		Map<Integer, List<PeriodoArea>> periodos = periodoAreaRepository.iniciadosEntre(desde, hasta).stream()
				.filter(periodo -> periodo.getFechaFin() != null)
				.collect(Collectors.groupingBy(periodo -> periodo.getArea().getIdArea()));

		Map<Integer, Acumulado> cantidades = new HashMap<>();
		for (Object[] fila : movimientoRepository.consolidadoPorArea(MOVIMIENTOS_DE_CONSUMO, desde, hasta)) {
			Integer idArea = ((Number) fila[0]).intValue();
			TipoMovimiento tipo = TipoMovimiento.valueOf(fila[1].toString());
			cantidades.computeIfAbsent(idArea, clave -> new Acumulado()).sumar(tipo, (BigDecimal) fila[2]);
		}

		return cantidades.entrySet().stream()
				.map(entrada -> {
					Area area = areas.get(entrada.getKey());
					if (area == null) {
						return null;
					}
					return filaArea(area, entrada.getValue(),
							periodos.getOrDefault(entrada.getKey(), List.of()));
				})
				.filter(Objects::nonNull)
				.sorted(Comparator.comparing(ConsolidadoAreaDTO::getArea, String.CASE_INSENSITIVE_ORDER))
				.toList();
	}

	private ConsolidadoAreaDTO filaArea(Area area, Acumulado cantidades, List<PeriodoArea> cerrados) {
		BigDecimal promedio = null;
		if (!cerrados.isEmpty()) {
			long dias = cerrados.stream()
					.mapToLong(periodo -> ChronoUnit.DAYS.between(periodo.getFechaInicio(),
							periodo.getFechaFin()))
					.sum();
			promedio = BigDecimal.valueOf(dias).divide(BigDecimal.valueOf(cerrados.size()), 1,
					RoundingMode.HALF_UP);
		}

		ConsolidadoAreaDTO dto = new ConsolidadoAreaDTO();
		dto.setIdArea(area.getIdArea());
		dto.setArea(area.getNombre());
		dto.setEntregado(cantidades.getEntregado());
		dto.setDevuelto(cantidades.getDevuelto());
		dto.setCantidad(cantidades.neto());
		dto.setDiasPromedio(promedio);
		dto.setPeriodos(cerrados.size());
		return dto;
	}

	private Map<Integer, Acumulado> porProducto(LocalDate desde, LocalDate hasta) {
		Map<Integer, Acumulado> mapa = new HashMap<>();
		for (Object[] fila : movimientoRepository.consolidadoPorProducto(MOVIMIENTOS_DE_CONSUMO, desde, hasta)) {
			Integer idProducto = ((Number) fila[0]).intValue();
			TipoMovimiento tipo = TipoMovimiento.valueOf(fila[1].toString());
			mapa.computeIfAbsent(idProducto, clave -> new Acumulado()).sumar(tipo, (BigDecimal) fila[2]);
		}
		for (Object[] fila : movimientoRepository.costoEntregadoPorProducto(TipoMovimiento.ENTREGA, desde,
				hasta)) {
			Integer idProducto = ((Number) fila[0]).intValue();
			mapa.computeIfAbsent(idProducto, clave -> new Acumulado()).setCosto((BigDecimal) fila[1]);
		}
		return mapa;
	}

	private Map<Integer, Producto> productosPorId() {
		return productoRepository.findAll().stream()
				.collect(Collectors.toMap(Producto::getIdProducto, Function.identity()));
	}

	private BigDecimal sumar(java.util.Collection<Acumulado> valores, Function<Acumulado, BigDecimal> campo) {
		return valores.stream().map(campo).reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	private YearMonth mesValido(String texto) {
		if (texto == null || texto.isBlank()) {
			return YearMonth.now();
		}
		try {
			return YearMonth.parse(texto.trim());
		} catch (DateTimeParseException e) {
			throw new ReglaNegocioException("El mes debe tener el formato AAAA-MM", HttpStatus.BAD_REQUEST);
		}
	}

	/** Entregado y devuelto de un producto o área, más el costo de lo entregado. */
	private static final class Acumulado {

		private BigDecimal entregado = BigDecimal.ZERO;
		private BigDecimal devuelto = BigDecimal.ZERO;
		private BigDecimal costo = BigDecimal.ZERO;

		void sumar(TipoMovimiento tipo, BigDecimal cantidad) {
			if (tipo == TipoMovimiento.DEVOLUCION) {
				devuelto = devuelto.add(cantidad);
			} else {
				entregado = entregado.add(cantidad);
			}
		}

		void setCosto(BigDecimal costo) {
			this.costo = costo == null ? BigDecimal.ZERO : costo;
		}

		BigDecimal neto() {
			return entregado.subtract(devuelto);
		}

		BigDecimal getEntregado() {
			return entregado;
		}

		BigDecimal getDevuelto() {
			return devuelto;
		}

		BigDecimal getCosto() {
			return costo;
		}
	}
}
