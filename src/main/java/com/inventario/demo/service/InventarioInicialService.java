package com.inventario.demo.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.inventario.demo.Dto.FilaInventarioDTO;
import com.inventario.demo.Dto.ImportacionInventarioDTO;
import com.inventario.demo.Dto.IngresoDTO;
import com.inventario.demo.Dto.LoteDTO;
import com.inventario.demo.interfaces.IngresoRepository;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.IInventarioInicialService;
import com.inventario.demo.modelo.Ingreso;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.service.InventarioInicialExcelService.FilaLeida;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Carga del inventario inicial (RF11, ECUS-08). Se hace en dos fases: la vista
 * previa no escribe nada y la confirmación crea un único ingreso de apertura
 * con un lote por fila. La fecha puede ser pasada (RN32), pero no futura.
 */
@Service
public class InventarioInicialService implements IInventarioInicialService {

	private static final String OBSERVACION = "Inventario inicial";

	private final InventarioInicialExcelService excel;
	private final ProductoRepository productoRepository;
	private final IngresoRepository ingresoRepository;
	private final LoteRepository loteRepository;
	private final MovimientoRepository movimientoRepository;
	private final AuditoriaService auditoria;

	public InventarioInicialService(InventarioInicialExcelService excel, ProductoRepository productoRepository,
			IngresoRepository ingresoRepository, LoteRepository loteRepository,
			MovimientoRepository movimientoRepository, AuditoriaService auditoria) {
		this.excel = excel;
		this.productoRepository = productoRepository;
		this.ingresoRepository = ingresoRepository;
		this.loteRepository = loteRepository;
		this.movimientoRepository = movimientoRepository;
		this.auditoria = auditoria;
	}

	@Override
	@Transactional(readOnly = true)
	public byte[] plantilla() {
		auditoria.exigirAdmin();
		return excel.plantilla(productoRepository.findByActivoTrueOrderByNombreAsc());
	}

	@Override
	@Transactional(readOnly = true)
	public ImportacionInventarioDTO previsualizar(MultipartFile archivo) {
		auditoria.exigirAdmin();
		return analizar(archivo);
	}

	@Override
	@Transactional
	public IngresoDTO confirmar(MultipartFile archivo, LocalDate fecha) {
		Usuario usuario = auditoria.exigirAdmin();
		if (ingresoRepository.existsByEsInicialTrue()) {
			throw new ReglaNegocioException("Ya existe un inventario inicial cargado", HttpStatus.CONFLICT);
		}
		ImportacionInventarioDTO previa = analizar(archivo);
		if (!previa.isPuedeConfirmar()) {
			throw new ReglaNegocioException(
					"Corregí las filas marcadas antes de confirmar el inventario inicial",
					HttpStatus.BAD_REQUEST);
		}
		LocalDate dia = fecha == null ? LocalDate.now() : fecha;
		if (dia.isAfter(LocalDate.now())) {
			throw new ReglaNegocioException("La fecha del inventario no puede ser futura",
					HttpStatus.BAD_REQUEST);
		}

		Ingreso ingreso = new Ingreso();
		ingreso.setFecha(dia);
		ingreso.setUsuario(usuario);
		ingreso.setObservacion(OBSERVACION);
		ingreso.setEsInicial(true);
		ingreso.setCreadoEn(LocalDateTime.now());
		Ingreso guardado;
		try {
			guardado = ingresoRepository.saveAndFlush(ingreso);
		} catch (DataIntegrityViolationException e) {
			throw new ReglaNegocioException("Ya existe un inventario inicial cargado", HttpStatus.CONFLICT);
		}

		List<LoteDTO> lotes = new ArrayList<>();
		for (FilaInventarioDTO fila : previa.getFilas()) {
			Producto producto = productoRepository.findById(fila.getIdProducto())
					.orElseThrow(() -> new ReglaNegocioException(
							"El producto " + fila.getProducto() + " ya no existe", HttpStatus.BAD_REQUEST));

			Lote lote = new Lote();
			lote.setProducto(producto);
			lote.setIngreso(guardado);
			lote.setCostoUnitario(fila.getCostoUnitario());
			lote.setFechaVencimiento(fila.getFechaVencimiento());
			lote.setCantidadInicial(fila.getCantidad());
			Lote loteGuardado = loteRepository.save(lote);

			Movimiento movimiento = new Movimiento();
			movimiento.setTipo(TipoMovimiento.INGRESO);
			movimiento.setFecha(dia);
			movimiento.setProducto(producto);
			movimiento.setLote(loteGuardado);
			movimiento.setCantidad(fila.getCantidad());
			movimiento.setCostoUnitario(fila.getCostoUnitario());
			movimiento.setUsuario(usuario);
			movimiento.setObservacion(OBSERVACION);
			movimiento.setCreadoEn(LocalDateTime.now());
			movimientoRepository.save(movimiento);

			LoteDTO loteDto = new LoteDTO();
			loteDto.setIdLote(loteGuardado.getIdLote());
			loteDto.setIdProducto(producto.getIdProducto());
			loteDto.setProducto(producto.getNombre());
			loteDto.setCantidad(fila.getCantidad());
			loteDto.setCostoUnitario(fila.getCostoUnitario());
			loteDto.setFechaVencimiento(fila.getFechaVencimiento());
			lotes.add(loteDto);
		}

		IngresoDTO respuesta = new IngresoDTO();
		respuesta.setIdIngreso(guardado.getIdIngreso());
		respuesta.setFecha(guardado.getFecha());
		respuesta.setUsuario(usuario.getUsuario());
		respuesta.setObservacion(guardado.getObservacion());
		respuesta.setEsInicial(true);
		respuesta.setCreadoEn(guardado.getCreadoEn());
		respuesta.setLotes(lotes);
		return respuesta;
	}

	private ImportacionInventarioDTO analizar(MultipartFile archivo) {
		List<FilaLeida> leidas = excel.leer(archivo);
		Map<String, Producto> porNombre = productoRepository.findByActivoTrueOrderByNombreAsc().stream()
				.collect(Collectors.toMap(producto -> normalizar(producto.getNombre()), Function.identity(),
						(primero, segundo) -> primero));

		List<FilaInventarioDTO> filas = new ArrayList<>();
		for (FilaLeida leida : leidas) {
			// La plantilla trae los 46 productos: una fila sin cantidad no se cuenta.
			if (leida.cantidad() == null && leida.errores().isEmpty()) {
				continue;
			}
			filas.add(aFila(leida, porNombre));
		}

		Map<Integer, Long> porProducto = filas.stream()
				.filter(fila -> fila.getIdProducto() != null)
				.collect(Collectors.groupingBy(FilaInventarioDTO::getIdProducto, Collectors.counting()));
		for (FilaInventarioDTO fila : filas) {
			if (fila.getIdProducto() != null && porProducto.get(fila.getIdProducto()) > 1) {
				fila.getErrores().add("Producto repetido");
			}
		}

		ImportacionInventarioDTO dto = new ImportacionInventarioDTO();
		dto.setFilas(filas);
		dto.setTotalFilas(filas.size());
		dto.setFilasConError((int) filas.stream().filter(fila -> !fila.getErrores().isEmpty()).count());
		dto.setFilasValidas(filas.size() - dto.getFilasConError());
		dto.setHayInventarioInicial(ingresoRepository.existsByEsInicialTrue());
		dto.setPuedeConfirmar(!dto.isHayInventarioInicial() && dto.getFilasConError() == 0
				&& dto.getFilasValidas() > 0);
		if (dto.isHayInventarioInicial()) {
			dto.setMensaje("Ya existe un inventario inicial cargado: no se puede repetir.");
		} else if (dto.getFilasValidas() == 0) {
			dto.setMensaje("El archivo no tiene filas con cantidad.");
		} else if (dto.getFilasConError() > 0) {
			dto.setMensaje("Corregí las filas marcadas antes de confirmar.");
		}
		return dto;
	}

	private FilaInventarioDTO aFila(FilaLeida leida, Map<String, Producto> porNombre) {
		FilaInventarioDTO fila = new FilaInventarioDTO();
		fila.setNumero(leida.numero());
		fila.setProducto(leida.producto());
		fila.setCantidad(leida.cantidad());
		fila.setCostoUnitario(leida.costoUnitario());
		fila.setFechaVencimiento(leida.fechaVencimiento());
		fila.getErrores().addAll(leida.errores());

		Producto producto = null;
		if (leida.producto().isBlank()) {
			fila.getErrores().add("Falta el producto");
		} else {
			producto = porNombre.get(normalizar(leida.producto()));
			if (producto == null) {
				fila.getErrores().add("El producto no existe en el catálogo");
			}
		}
		if (leida.cantidad() == null && leida.errores().isEmpty()) {
			fila.getErrores().add("Falta la cantidad");
		}
		if (leida.cantidad() != null && leida.cantidad().compareTo(BigDecimal.ZERO) <= 0) {
			fila.getErrores().add("La cantidad debe ser mayor que cero");
		}
		if (leida.costoUnitario() == null) {
			fila.getErrores().add("Falta el costo unitario");
		} else if (leida.costoUnitario().compareTo(BigDecimal.ZERO) < 0) {
			fila.getErrores().add("El costo no puede ser negativo");
		}
		if (producto != null) {
			fila.setIdProducto(producto.getIdProducto());
			fila.setUnidad(producto.getUnidad() == null ? null : producto.getUnidad().name());
			boolean fechaInvalida = leida.errores().stream()
					.anyMatch(error -> error.startsWith("Fecha de vencimiento"));
			if (producto.isControlaVencimiento() && leida.fechaVencimiento() == null && !fechaInvalida) {
				fila.getErrores().add("El vencimiento es obligatorio para este producto");
			}
		}
		return fila;
	}

	private String normalizar(String texto) {
		String sinAcentos = Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "");
		return sinAcentos.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
	}
}
