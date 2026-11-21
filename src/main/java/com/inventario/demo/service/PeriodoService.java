package com.inventario.demo.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.CierrePeriodoDTO;
import com.inventario.demo.Dto.PeriodoDTO;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.PeriodoAreaRepository;
import com.inventario.demo.interfacesService.IPeriodoService;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.PeriodoArea;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ModeloNotFoundException;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Períodos por área y producto (RN09, RN27). La apertura y el cierre automático
 * los hace la entrega, en su misma transacción (D30); acá solo se consultan y
 * se cierra a mano cuando corresponde (RN34).
 */
@Service
public class PeriodoService implements IPeriodoService {

	private static final int MOTIVO_MAXIMO = 255;
	private static final List<TipoMovimiento> MOVIMIENTOS_DEL_PERIODO = List.of(TipoMovimiento.ENTREGA,
			TipoMovimiento.DEVOLUCION);

	private final PeriodoAreaRepository periodoAreaRepository;
	private final MovimientoRepository movimientoRepository;
	private final AuditoriaService auditoria;

	public PeriodoService(PeriodoAreaRepository periodoAreaRepository, MovimientoRepository movimientoRepository,
			AuditoriaService auditoria) {
		this.periodoAreaRepository = periodoAreaRepository;
		this.movimientoRepository = movimientoRepository;
		this.auditoria = auditoria;
	}

	@Override
	@Transactional(readOnly = true)
	public List<PeriodoDTO> listar(Integer idArea, Integer idProducto) {
		List<PeriodoArea> periodos = periodoAreaRepository.buscar(idArea, idProducto);
		return construir(periodos, movimientos(idArea, idProducto));
	}

	@Override
	@Transactional
	public PeriodoDTO cerrar(Integer id, CierrePeriodoDTO dto) {
		Usuario usuario = auditoria.exigirAdmin();
		String motivo = motivoValido(dto == null ? null : dto.getMotivo());
		PeriodoArea periodo = buscar(id);
		if (periodo.getFechaFin() != null) {
			throw new ReglaNegocioException("Ese período ya está cerrado", HttpStatus.CONFLICT);
		}
		LocalDate hoy = LocalDate.now();
		if (hoy.isBefore(periodo.getFechaInicio())) {
			throw new ReglaNegocioException("El cierre no puede ser anterior al inicio del período",
					HttpStatus.BAD_REQUEST);
		}
		LocalDateTime ahora = LocalDateTime.now();
		periodo.setFechaFin(hoy);
		periodo.setMotivoCierre(motivo);
		periodo.setUsuarioCierre(usuario);
		periodo.setActualizadoEn(ahora);
		periodo.setActualizadoPor(usuario);
		PeriodoArea guardado = periodoAreaRepository.save(periodo);

		Integer idArea = guardado.getArea().getIdArea();
		Integer idProducto = guardado.getProducto().getIdProducto();
		return construir(periodoAreaRepository.buscar(idArea, idProducto), movimientos(idArea, idProducto)).stream()
				.filter(dtoPeriodo -> dtoPeriodo.getIdPeriodo().equals(guardado.getIdPeriodo()))
				.findFirst()
				.orElseThrow(() -> new ModeloNotFoundException("Período no encontrado"));
	}

	private List<Movimiento> movimientos(Integer idArea, Integer idProducto) {
		return movimientoRepository.movimientosDeAreaYProducto(idArea, idProducto, MOVIMIENTOS_DEL_PERIODO);
	}

	/**
	 * Cada período nace con una entrega, así que el k-ésimo período de un par
	 * empieza en la k-ésima entrega y termina justo antes de la siguiente. Esto
	 * resuelve el caso de dos entregas el mismo día (un período de 0 días): las
	 * fechas solas no alcanzan para saber cuál entrega abrió cada uno.
	 */
	private List<PeriodoDTO> construir(List<PeriodoArea> periodos, List<Movimiento> movimientos) {
		Map<String, List<PeriodoArea>> porPar = periodos.stream()
				.collect(Collectors.groupingBy(this::clave));
		Map<String, List<Movimiento>> movimientosPorPar = movimientos.stream()
				.collect(Collectors.groupingBy(m -> clave(m.getArea().getIdArea(),
						m.getProducto().getIdProducto())));

		Map<Integer, PeriodoDTO> dtos = new HashMap<>();
		for (Map.Entry<String, List<PeriodoArea>> entrada : porPar.entrySet()) {
			List<PeriodoArea> delPar = new ArrayList<>(entrada.getValue());
			delPar.sort(Comparator.comparing(PeriodoArea::getFechaInicio)
					.thenComparing(PeriodoArea::getIdPeriodo));
			List<Movimiento> delParMovimientos = movimientosPorPar.getOrDefault(entrada.getKey(), List.of());
			List<Integer> aperturas = aperturas(delParMovimientos);
			for (int indice = 0; indice < delPar.size(); indice++) {
				int desde = indice < aperturas.size() ? aperturas.get(indice) : delParMovimientos.size();
				int hasta = indice + 1 < aperturas.size() ? aperturas.get(indice + 1)
						: delParMovimientos.size();
				dtos.put(delPar.get(indice).getIdPeriodo(),
						aDto(delPar.get(indice), delParMovimientos.subList(desde, hasta)));
			}
		}

		return periodos.stream().map(periodo -> dtos.get(periodo.getIdPeriodo())).toList();
	}

	private List<Integer> aperturas(List<Movimiento> movimientos) {
		List<Integer> indices = new ArrayList<>();
		for (int indice = 0; indice < movimientos.size(); indice++) {
			if (movimientos.get(indice).getTipo() == TipoMovimiento.ENTREGA) {
				indices.add(indice);
			}
		}
		return indices;
	}

	private PeriodoArea buscar(Integer id) {
		if (id == null) {
			throw new ReglaNegocioException("El período es obligatorio", HttpStatus.BAD_REQUEST);
		}
		return periodoAreaRepository.findById(id)
				.orElseThrow(() -> new ModeloNotFoundException("Período no encontrado"));
	}

	private String motivoValido(String motivo) {
		if (motivo == null || motivo.isBlank()) {
			throw new ReglaNegocioException("Indicá el motivo del cierre", HttpStatus.BAD_REQUEST);
		}
		String limpio = motivo.trim().replaceAll("\\s+", " ");
		if (limpio.length() > MOTIVO_MAXIMO) {
			throw new ReglaNegocioException(
					"El motivo no puede superar los " + MOTIVO_MAXIMO + " caracteres", HttpStatus.BAD_REQUEST);
		}
		return limpio;
	}

	private PeriodoDTO aDto(PeriodoArea periodo, List<Movimiento> movimientos) {
		BigDecimal entregado = BigDecimal.ZERO;
		BigDecimal devuelto = BigDecimal.ZERO;
		int entregas = 0;
		for (Movimiento movimiento : movimientos) {
			if (movimiento.getTipo() == TipoMovimiento.DEVOLUCION) {
				devuelto = devuelto.add(movimiento.getCantidad());
			} else {
				entregado = entregado.add(movimiento.getCantidad());
				entregas++;
			}
		}

		PeriodoDTO dto = new PeriodoDTO();
		dto.setIdPeriodo(periodo.getIdPeriodo());
		dto.setIdArea(periodo.getArea().getIdArea());
		dto.setArea(periodo.getArea().getNombre());
		dto.setIdProducto(periodo.getProducto().getIdProducto());
		dto.setProducto(periodo.getProducto().getNombre());
		dto.setUnidad(periodo.getProducto().getUnidad());
		dto.setFechaInicio(periodo.getFechaInicio());
		dto.setFechaFin(periodo.getFechaFin());
		dto.setAbierto(periodo.getFechaFin() == null);
		dto.setDias(periodo.getFechaFin() == null ? null
				: ChronoUnit.DAYS.between(periodo.getFechaInicio(), periodo.getFechaFin()));
		dto.setMotivoCierre(periodo.getMotivoCierre());
		dto.setUsuarioCierre(periodo.getUsuarioCierre() == null ? null
				: periodo.getUsuarioCierre().getUsuario());
		dto.setCantidadEntregada(entregado);
		dto.setCantidadDevuelta(devuelto);
		dto.setEntregas(entregas);
		return dto;
	}

	private String clave(PeriodoArea periodo) {
		return clave(periodo.getArea().getIdArea(), periodo.getProducto().getIdProducto());
	}

	private String clave(Integer idArea, Integer idProducto) {
		return idArea + "|" + idProducto;
	}
}
