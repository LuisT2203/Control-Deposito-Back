package com.inventario.demo.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.ProductoDTO;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfaces.UsuarioRepository;
import com.inventario.demo.interfacesService.IProductoService;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ModeloNotFoundException;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Catalogo de productos del deposito. El producto se identifica por su nombre
 * completo (D34): no hay marca ni tamano separados y el nombre es unico.
 */
@Service
public class ProductoService implements IProductoService {

	private static final int NOMBRE_MAXIMO = 100;

	private final ProductoRepository productoRepository;
	private final UsuarioRepository usuarioRepository;

	public ProductoService(ProductoRepository productoRepository, UsuarioRepository usuarioRepository) {
		this.productoRepository = productoRepository;
		this.usuarioRepository = usuarioRepository;
	}

	@Override
	@Transactional(readOnly = true)
	public List<ProductoDTO> listar(boolean incluirInactivos) {
		List<Producto> productos = incluirInactivos
				? productoRepository.findAllByOrderByNombreAsc()
				: productoRepository.findByActivoTrueOrderByNombreAsc();
		return productos.stream().map(this::aDto).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public ProductoDTO listarId(Integer id) {
		return aDto(buscar(id));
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
		return aDto(productoRepository.save(producto));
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
		return aDto(productoRepository.save(producto));
	}

	@Override
	@Transactional
	public ProductoDTO cambiarActivo(Integer id, boolean activo) {
		Producto producto = buscar(id);
		producto.setActivo(activo);
		marcarAuditoria(producto);
		return aDto(productoRepository.save(producto));
	}

	private void copiarDatos(Producto producto, ProductoDTO dto, String nombre) {
		producto.setNombre(nombre);
		producto.setUnidad(dto.getUnidad() == null ? UnidadMedida.UND : dto.getUnidad());
		producto.setStockMinimo(dto.getStockMinimo() == null ? BigDecimal.ZERO : dto.getStockMinimo());
		producto.setControlaVencimiento(dto.isControlaVencimiento());
	}

	private void marcarAuditoria(Producto producto) {
		producto.setActualizadoEn(LocalDateTime.now());
		producto.setActualizadoPor(usuarioActual());
	}

	private Usuario usuarioActual() {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth == null || auth.getName() == null || auth.getName().isBlank()
				|| "anonymousUser".equals(auth.getName())) {
			return null;
		}
		return usuarioRepository.findByUsuario(auth.getName()).orElse(null);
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

	private ProductoDTO aDto(Producto producto) {
		ProductoDTO dto = new ProductoDTO();
		dto.setIdProducto(producto.getIdProducto());
		dto.setNombre(producto.getNombre());
		dto.setUnidad(producto.getUnidad());
		dto.setStockMinimo(producto.getStockMinimo());
		dto.setControlaVencimiento(producto.isControlaVencimiento());
		dto.setActivo(producto.isActivo());
		dto.setActualizadoEn(producto.getActualizadoEn());
		dto.setActualizadoPor(producto.getActualizadoPor() == null ? null
				: producto.getActualizadoPor().getUsuario());
		return dto;
	}
}
