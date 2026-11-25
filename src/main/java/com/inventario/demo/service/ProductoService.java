package com.inventario.demo.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.LoteResumenDTO;
import com.inventario.demo.Dto.ProductoDTO;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.IProductoService;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.utils.ModeloNotFoundException;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Catalogo de productos del deposito. El producto se identifica por su nombre
 * completo (D34): no hay marca ni tamano separados y el nombre es unico.
 */
@Service
public class ProductoService implements IProductoService {

	private static final int NOMBRE_MAXIMO = 100;
	private static final Comparator<LoteResumenDTO> POR_VENCIMIENTO = Comparator
			.comparing(LoteResumenDTO::getFechaVencimiento, Comparator.nullsLast(Comparator.naturalOrder()))
			.thenComparing(LoteResumenDTO::getIdLote);

	private final ProductoRepository productoRepository;
	private final LoteRepository loteRepository;
	private final SaldoService saldoService;
	private final AuditoriaService auditoria;

	public ProductoService(ProductoRepository productoRepository, LoteRepository loteRepository,
			SaldoService saldoService, AuditoriaService auditoria) {
		this.productoRepository = productoRepository;
		this.loteRepository = loteRepository;
		this.saldoService = saldoService;
		this.auditoria = auditoria;
	}

	@Override
	@Transactional(readOnly = true)
	public List<ProductoDTO> listar(boolean incluirInactivos) {
		List<Producto> productos = incluirInactivos
				? productoRepository.findAllByOrderByNombreAsc()
				: productoRepository.findByActivoTrueOrderByNombreAsc();
		Map<Integer, BigDecimal> saldos = saldoService.saldos();
		Map<Integer, List<LoteResumenDTO>> lotes = lotesPorProducto();
		return productos.stream()
				.map(producto -> aDto(producto, saldos.get(producto.getIdProducto()),
						lotes.getOrDefault(producto.getIdProducto(), List.of())))
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public ProductoDTO listarId(Integer id) {
		Producto producto = buscar(id);
		return aDto(producto, saldoService.saldoDe(producto.getIdProducto()), lotesDe(producto));
	}

	@Override
	@Transactional
	public ProductoDTO guardar(ProductoDTO dto) {
		String nombre = nombreValido(dto.getNombre());
		if (productoRepository.existsByNombreIgnoreCase(nombre)) {
			throw new ReglaNegocioException("Ya existe un producto con ese nombre", HttpStatus.CONFLICT);
		}
		Producto producto = new Producto();
		copiarDatos(producto, dto, nombre);
		producto.setActivo(true);
		marcarAuditoria(producto);
		return aDto(productoRepository.save(producto), BigDecimal.ZERO, List.of());
	}

	@Override
	@Transactional
	public ProductoDTO actualizar(ProductoDTO dto) {
		if (dto.getIdProducto() == null) {
			throw new ReglaNegocioException("El producto es obligatorio", HttpStatus.BAD_REQUEST);
		}
		Producto producto = buscar(dto.getIdProducto());
		String nombre = nombreValido(dto.getNombre());
		if (productoRepository.existsByNombreIgnoreCaseAndIdProductoNot(nombre, producto.getIdProducto())) {
			throw new ReglaNegocioException("Ya existe un producto con ese nombre", HttpStatus.CONFLICT);
		}
		copiarDatos(producto, dto, nombre);
		marcarAuditoria(producto);
		Producto guardado = productoRepository.save(producto);
		return aDto(guardado, saldoService.saldoDe(guardado.getIdProducto()), lotesDe(guardado));
	}

	@Override
	@Transactional
	public ProductoDTO cambiarActivo(Integer id, boolean activo) {
		Producto producto = buscar(id);
		producto.setActivo(activo);
		marcarAuditoria(producto);
		Producto guardado = productoRepository.save(producto);
		return aDto(guardado, saldoService.saldoDe(guardado.getIdProducto()), lotesDe(guardado));
	}

	private void copiarDatos(Producto producto, ProductoDTO dto, String nombre) {
		producto.setNombre(nombre);
		producto.setUnidad(dto.getUnidad() == null ? UnidadMedida.UND : dto.getUnidad());
		producto.setStockMinimo(dto.getStockMinimo() == null ? BigDecimal.ZERO : dto.getStockMinimo());
		producto.setControlaVencimiento(dto.isControlaVencimiento());
		producto.setUnaPorArea(dto.isUnaPorArea());
		producto.setDescuentaAlTerminar(dto.isDescuentaAlTerminar());
	}

	private void marcarAuditoria(Producto producto) {
		producto.setActualizadoEn(LocalDateTime.now());
		producto.setActualizadoPor(auditoria.usuarioActual());
	}

	private Producto buscar(Integer id) {
		if (id == null) {
			throw new ReglaNegocioException("El producto es obligatorio", HttpStatus.BAD_REQUEST);
		}
		return productoRepository.findById(id)
				.orElseThrow(() -> new ModeloNotFoundException("Producto no encontrado"));
	}

	private String nombreValido(String nombre) {
		if (nombre == null || nombre.isBlank()) {
			throw new ReglaNegocioException("El nombre es obligatorio", HttpStatus.BAD_REQUEST);
		}
		String limpio = nombre.trim().replaceAll("\\s+", " ");
		if (limpio.length() > NOMBRE_MAXIMO) {
			throw new ReglaNegocioException("El nombre no puede superar los " + NOMBRE_MAXIMO + " caracteres",
					HttpStatus.BAD_REQUEST);
		}
		return limpio;
	}

	private ProductoDTO aDto(Producto producto, BigDecimal stock, List<LoteResumenDTO> lotes) {
		ProductoDTO dto = new ProductoDTO();
		dto.setIdProducto(producto.getIdProducto());
		dto.setNombre(producto.getNombre());
		dto.setUnidad(producto.getUnidad());
		dto.setStockMinimo(producto.getStockMinimo());
		dto.setControlaVencimiento(producto.isControlaVencimiento());
		dto.setUnaPorArea(producto.isUnaPorArea());
		dto.setDescuentaAlTerminar(producto.isDescuentaAlTerminar());
		dto.setActivo(producto.isActivo());
		dto.setStock(stock == null ? BigDecimal.ZERO : stock);
		dto.setLotes(lotes);
		dto.setActualizadoEn(producto.getActualizadoEn());
		dto.setActualizadoPor(producto.getActualizadoPor() == null ? null
				: producto.getActualizadoPor().getUsuario());
		return dto;
	}

	private Map<Integer, List<LoteResumenDTO>> lotesPorProducto() {
		Map<Integer, BigDecimal> saldos = saldoService.saldosPorLote();
		Map<Integer, List<LoteResumenDTO>> porProducto = new HashMap<>();
		for (Lote lote : loteRepository.findAll()) {
			BigDecimal saldo = saldos.getOrDefault(lote.getIdLote(), BigDecimal.ZERO);
			if (saldo.compareTo(BigDecimal.ZERO) <= 0) {
				continue;
			}
			porProducto.computeIfAbsent(lote.getProducto().getIdProducto(), clave -> new ArrayList<>())
					.add(aLote(lote, saldo));
		}
		porProducto.values().forEach(lista -> lista.sort(POR_VENCIMIENTO));
		return porProducto;
	}

	private List<LoteResumenDTO> lotesDe(Producto producto) {
		Map<Integer, BigDecimal> saldos = saldoService.saldosPorLote(producto.getIdProducto());
		return loteRepository
				.findByProductoIdProductoOrderByFechaVencimientoAscIdLoteAsc(producto.getIdProducto()).stream()
				.map(lote -> aLote(lote, saldos.getOrDefault(lote.getIdLote(), BigDecimal.ZERO)))
				.filter(lote -> lote.getCantidad().compareTo(BigDecimal.ZERO) > 0)
				.sorted(POR_VENCIMIENTO)
				.toList();
	}

	private LoteResumenDTO aLote(Lote lote, BigDecimal saldo) {
		LoteResumenDTO dto = new LoteResumenDTO();
		dto.setIdLote(lote.getIdLote());
		dto.setCantidad(saldo);
		dto.setFechaVencimiento(lote.getFechaVencimiento());
		return dto;
	}
}
