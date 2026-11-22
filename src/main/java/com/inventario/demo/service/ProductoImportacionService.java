package com.inventario.demo.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.inventario.demo.Dto.FilaProductoDTO;
import com.inventario.demo.Dto.ImportacionProductoDTO;
import com.inventario.demo.Dto.ResultadoImportacionProductoDTO;
import com.inventario.demo.interfaces.IngresoRepository;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.IProductoImportacionService;
import com.inventario.demo.modelo.Ingreso;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.service.ProductoExcelService.FilaLeida;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Alta de productos por Excel con stock inicial (W2). Cada fila crea la ficha,
 * un ingreso normal con fecha de hoy y su lote, así el saldo y el kárdex salen
 * de los movimientos como todo lo demás. No es el inventario inicial (D49): ese
 * sigue siendo un único ingreso marcado y sobre los productos existentes.
 */
@Service
public class ProductoImportacionService implements IProductoImportacionService {

	private static final String OBSERVACION = "Alta por Excel";
	private static final int NOMBRE_MAXIMO = 100;

	private final ProductoExcelService excel;
	private final ProductoRepository productoRepository;
	private final IngresoRepository ingresoRepository;
	private final LoteRepository loteRepository;
	private final MovimientoRepository movimientoRepository;
	private final AuditoriaService auditoria;

	public ProductoImportacionService(ProductoExcelService excel, ProductoRepository productoRepository,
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
		return excel.plantilla();
	}

	@Override
	@Transactional(readOnly = true)
	public ImportacionProductoDTO previsualizar(MultipartFile archivo) {
		auditoria.exigirAdmin();
		return analizar(archivo);
	}

	@Override
	@Transactional
	public ResultadoImportacionProductoDTO confirmar(MultipartFile archivo) {
		Usuario usuario = auditoria.exigirAdmin();
		ImportacionProductoDTO previa = analizar(archivo);
		if (!previa.isPuedeConfirmar()) {
			throw new ReglaNegocioException("Corregí las filas marcadas antes de confirmar el alta",
					HttpStatus.BAD_REQUEST);
		}

		LocalDate hoy = LocalDate.now();
		Ingreso ingreso = new Ingreso();
		ingreso.setFecha(hoy);
		ingreso.setUsuario(usuario);
		ingreso.setObservacion(OBSERVACION);
		ingreso.setEsInicial(false);
		ingreso.setCreadoEn(LocalDateTime.now());
		Ingreso guardado = ingresoRepository.save(ingreso);

		BigDecimal unidades = BigDecimal.ZERO;
		BigDecimal costoTotal = BigDecimal.ZERO;
		for (FilaProductoDTO fila : previa.getFilas()) {
			Producto producto = new Producto();
			producto.setNombre(fila.getNombre());
			producto.setUnidad(fila.getUnidad());
			producto.setStockMinimo(fila.getStockMinimo() == null ? BigDecimal.ZERO : fila.getStockMinimo());
			producto.setControlaVencimiento(fila.isControlaVencimiento());
			producto.setUnaPorArea(fila.isUnaPorArea());
			producto.setActivo(fila.isActivo());
			producto.setActualizadoEn(LocalDateTime.now());
			producto.setActualizadoPor(usuario);
			Producto productoGuardado = productoRepository.save(producto);

			Lote lote = new Lote();
			lote.setProducto(productoGuardado);
			lote.setIngreso(guardado);
			lote.setCostoUnitario(fila.getCostoUnitario());
			lote.setFechaVencimiento(fila.getFechaVencimiento());
			lote.setCantidadInicial(fila.getCantidad());
			Lote loteGuardado = loteRepository.save(lote);

			Movimiento movimiento = new Movimiento();
			movimiento.setTipo(TipoMovimiento.INGRESO);
			movimiento.setFecha(hoy);
			movimiento.setProducto(productoGuardado);
			movimiento.setLote(loteGuardado);
			movimiento.setCantidad(fila.getCantidad());
			movimiento.setCostoUnitario(fila.getCostoUnitario());
			movimiento.setUsuario(usuario);
			movimiento.setObservacion(OBSERVACION);
			movimiento.setCreadoEn(LocalDateTime.now());
			movimientoRepository.save(movimiento);

			unidades = unidades.add(fila.getCantidad());
			costoTotal = costoTotal.add(fila.getCantidad().multiply(fila.getCostoUnitario()));
		}

		ResultadoImportacionProductoDTO resultado = new ResultadoImportacionProductoDTO();
		resultado.setIdIngreso(guardado.getIdIngreso());
		resultado.setFecha(hoy);
		resultado.setProductos(previa.getFilas().size());
		resultado.setUnidades(unidades);
		resultado.setCostoTotal(costoTotal);
		return resultado;
	}

	private ImportacionProductoDTO analizar(MultipartFile archivo) {
		List<FilaLeida> leidas = excel.leer(archivo);
		Map<String, Producto> existentes = new HashMap<>();
		for (Producto producto : productoRepository.findAll()) {
			existentes.putIfAbsent(ProductoExcelService.normalizar(producto.getNombre()), producto);
		}

		List<FilaProductoDTO> filas = new ArrayList<>();
		Map<String, Integer> vistos = new HashMap<>();
		for (FilaLeida leida : leidas) {
			FilaProductoDTO fila = aFila(leida, existentes);
			String clave = ProductoExcelService.normalizar(leida.nombre());
			if (!clave.isEmpty()) {
				vistos.merge(clave, 1, Integer::sum);
			}
			filas.add(fila);
		}
		for (FilaProductoDTO fila : filas) {
			String clave = ProductoExcelService.normalizar(fila.getNombre());
			if (vistos.getOrDefault(clave, 0) > 1) {
				fila.getErrores().add("Producto repetido en el archivo");
			}
		}

		ImportacionProductoDTO dto = new ImportacionProductoDTO();
		dto.setFilas(filas);
		dto.setTotalFilas(filas.size());
		dto.setFilasConError((int) filas.stream().filter(fila -> !fila.getErrores().isEmpty()).count());
		dto.setFilasValidas(filas.size() - dto.getFilasConError());
		dto.setPuedeConfirmar(dto.getFilasValidas() > 0 && dto.getFilasConError() == 0);
		if (filas.isEmpty()) {
			dto.setMensaje("El archivo no tiene filas con datos.");
		} else if (dto.getFilasConError() > 0) {
			dto.setMensaje("Corregí las filas marcadas antes de confirmar.");
		}
		return dto;
	}

	private FilaProductoDTO aFila(FilaLeida leida, Map<String, Producto> existentes) {
		FilaProductoDTO fila = new FilaProductoDTO();
		fila.setNumero(leida.numero());
		fila.setNombre(leida.nombre());
		fila.setStockMinimo(leida.stockMinimo());
		fila.setControlaVencimiento(Boolean.TRUE.equals(leida.controlaVencimiento()));
		fila.setUnaPorArea(Boolean.TRUE.equals(leida.unaPorArea()));
		fila.setActivo(!Boolean.FALSE.equals(leida.activo()));
		fila.setCantidad(leida.cantidad());
		fila.setCostoUnitario(leida.costoUnitario());
		fila.setFechaVencimiento(leida.fechaVencimiento());
		fila.getErrores().addAll(leida.errores());

		if (leida.nombre().isBlank()) {
			fila.getErrores().add("Falta el nombre");
		} else {
			if (leida.nombre().length() > NOMBRE_MAXIMO) {
				fila.getErrores().add("El nombre no puede superar los " + NOMBRE_MAXIMO + " caracteres");
			}
			if (existentes.containsKey(ProductoExcelService.normalizar(leida.nombre()))) {
				fila.getErrores().add("Ya existe un producto con ese nombre");
			}
		}

		fila.setUnidad(ProductoExcelService.unidad(leida.unidad(), fila.getErrores()));

		BigDecimal minimo = leida.stockMinimo();
		if (minimo == null) {
			fila.setStockMinimo(BigDecimal.ZERO);
		} else if (minimo.compareTo(BigDecimal.ZERO) < 0) {
			fila.getErrores().add("El stock mínimo no puede ser negativo");
		}

		if (leida.cantidad() == null) {
			fila.getErrores().add("Falta la cantidad");
		} else if (leida.cantidad().compareTo(BigDecimal.ZERO) <= 0) {
			fila.getErrores().add("La cantidad debe ser mayor que cero");
		}

		if (leida.costoUnitario() == null) {
			fila.getErrores().add("Falta el costo unitario");
		} else if (leida.costoUnitario().compareTo(BigDecimal.ZERO) < 0) {
			fila.getErrores().add("El costo no puede ser negativo");
		}

		boolean fechaInvalida = leida.errores().stream().anyMatch(error -> error.startsWith("Vencimiento"));
		if (fila.isControlaVencimiento() && leida.fechaVencimiento() == null && !fechaInvalida) {
			fila.getErrores().add("El vencimiento es obligatorio para este producto");
		}
		if (leida.fechaVencimiento() != null && leida.fechaVencimiento().isBefore(LocalDate.now().minusYears(5))) {
			fila.getErrores().add("El vencimiento es demasiado viejo");
		}
		return fila;
	}
}
