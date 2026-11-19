package com.inventario.demo.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.AreaDTO;
import com.inventario.demo.interfaces.AreaProductoRepository;
import com.inventario.demo.interfaces.AreaRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfaces.ResponsableRepository;
import com.inventario.demo.interfacesService.IAreaService;
import com.inventario.demo.modelo.Area;
import com.inventario.demo.modelo.AreaProducto;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.Responsable;
import com.inventario.demo.utils.ModeloNotFoundException;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Áreas del colegio con su responsable y sus productos habilitados.
 *
 * <p>Las habilitaciones se reemplazan completas en cada edición: la pantalla
 * manda la lista final y el servidor la deja tal cual, previa validación. Las
 * reglas por tipo de área (RN33) no se codifican acá: la semilla define el
 * estado correcto y el servidor solo impide habilitar fichas dadas de baja.
 */
@Service
public class AreaService implements IAreaService {

	private static final int NOMBRE_MAXIMO = 80;
	private static final int NUMERO_MAXIMO = 10;

	private final AreaRepository areaRepository;
	private final AreaProductoRepository areaProductoRepository;
	private final ProductoRepository productoRepository;
	private final ResponsableRepository responsableRepository;
	private final AuditoriaService auditoria;

	public AreaService(AreaRepository areaRepository, AreaProductoRepository areaProductoRepository,
			ProductoRepository productoRepository, ResponsableRepository responsableRepository,
			AuditoriaService auditoria) {
		this.areaRepository = areaRepository;
		this.areaProductoRepository = areaProductoRepository;
		this.productoRepository = productoRepository;
		this.responsableRepository = responsableRepository;
		this.auditoria = auditoria;
	}

	@Override
	@Transactional(readOnly = true)
	public List<AreaDTO> listar(boolean incluirInactivas) {
		List<Area> areas = incluirInactivas
				? areaRepository.findAllByOrderByNombreAsc()
				: areaRepository.findByActivoTrueOrderByNombreAsc();
		Map<Integer, List<Producto>> habilitados = habilitadosPorArea(areas);
		return areas.stream()
				.map(area -> aDto(area, habilitados.getOrDefault(area.getIdArea(), List.of())))
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public AreaDTO listarId(Integer id) {
		Area area = buscar(id);
		List<Producto> productos = areaProductoRepository.porArea(List.of(area.getIdArea())).stream()
				.map(AreaProducto::getProducto)
				.toList();
		return aDto(area, productos);
	}

	@Override
	@Transactional
	public AreaDTO guardar(AreaDTO dto) {
		String nombre = nombreValido(dto.getNombre());
		if (areaRepository.existsByNombreIgnoreCase(nombre)) {
			throw new ReglaNegocioException("Ya existe un área con ese nombre", HttpStatus.CONFLICT);
		}
		String numero = numeroValido(dto.getNumero());
		validarNumeroLibre(numero, null);

		Area area = new Area();
		copiarDatos(area, dto, nombre, numero);
		area.setActivo(true);
		marcarAuditoria(area);
		Area guardada = areaRepository.save(area);
		List<Producto> habilitados = reemplazarHabilitaciones(guardada, dto.getIdsProductos());
		return aDto(guardada, habilitados);
	}

	@Override
	@Transactional
	public AreaDTO actualizar(AreaDTO dto) {
		if (dto.getIdArea() == null) {
			throw new ReglaNegocioException("El área es obligatoria", HttpStatus.BAD_REQUEST);
		}
		Area area = buscar(dto.getIdArea());
		String nombre = nombreValido(dto.getNombre());
		if (areaRepository.existsByNombreIgnoreCaseAndIdAreaNot(nombre, area.getIdArea())) {
			throw new ReglaNegocioException("Ya existe un área con ese nombre", HttpStatus.CONFLICT);
		}
		String numero = numeroValido(dto.getNumero());
		validarNumeroLibre(numero, area.getIdArea());

		copiarDatos(area, dto, nombre, numero);
		marcarAuditoria(area);
		areaRepository.save(area);
		List<Producto> habilitados = reemplazarHabilitaciones(area, dto.getIdsProductos());
		return aDto(area, habilitados);
	}

	@Override
	@Transactional
	public AreaDTO cambiarActivo(Integer id, boolean activo) {
		Area area = buscar(id);
		area.setActivo(activo);
		marcarAuditoria(area);
		areaRepository.save(area);
		List<Producto> productos = areaProductoRepository.porArea(List.of(area.getIdArea())).stream()
				.map(AreaProducto::getProducto)
				.toList();
		return aDto(area, productos);
	}

	/**
	 * Deja en la base exactamente los productos pedidos. Devuelve la lista ya
	 * ordenada por nombre para armar la respuesta sin otra consulta.
	 */
	private List<Producto> reemplazarHabilitaciones(Area area, List<Integer> idsProductos) {
		if (idsProductos == null) {
			return habilitacionesActuales(area);
		}
		List<Integer> ids = new ArrayList<>(new LinkedHashSet<>(idsProductos.stream().filter(Objects::nonNull).toList()));

		List<Producto> productos = new ArrayList<>();
		if (!ids.isEmpty()) {
			productos.addAll(productoRepository.findAllById(ids));
			if (productos.size() != ids.size()) {
				throw new ReglaNegocioException("Alguno de los productos habilitados no existe",
						HttpStatus.BAD_REQUEST);
			}
			productos.sort(Comparator.comparing(Producto::getNombre, String.CASE_INSENSITIVE_ORDER));
			for (Producto producto : productos) {
				if (!producto.isActivo()) {
					throw new ReglaNegocioException(
							"No se puede habilitar un producto dado de baja: " + producto.getNombre(),
							HttpStatus.CONFLICT);
				}
			}
		}

		areaProductoRepository.borrarHabilitaciones(area.getIdArea());
		List<AreaProducto> filas = productos.stream().map(producto -> {
			AreaProducto fila = new AreaProducto();
			fila.setArea(area);
			fila.setProducto(producto);
			return fila;
		}).toList();
		areaProductoRepository.saveAll(filas);
		return productos;
	}

	/** Un PUT que no manda `idsProductos` conserva lo que ya estaba habilitado. */
	private List<Producto> habilitacionesActuales(Area area) {
		if (area.getIdArea() == null) {
			return List.of();
		}
		return areaProductoRepository.porArea(List.of(area.getIdArea())).stream()
				.map(AreaProducto::getProducto)
				.toList();
	}

	private Map<Integer, List<Producto>> habilitadosPorArea(List<Area> areas) {		if (areas.isEmpty()) {
			return Map.of();
		}
		List<Integer> ids = areas.stream().map(Area::getIdArea).toList();
		return areaProductoRepository.porArea(ids).stream()
				.collect(Collectors.groupingBy(fila -> fila.getArea().getIdArea(),
						Collectors.mapping(AreaProducto::getProducto, Collectors.toList())));
	}

	private void copiarDatos(Area area, AreaDTO dto, String nombre, String numero) {
		area.setNombre(nombre);
		area.setTipo(dto.getTipo());
		area.setNumero(numero);
		area.setResponsable(responsableActivo(dto.getIdResponsable()));
	}

	private Responsable responsableActivo(Integer idResponsable) {
		if (idResponsable == null) {
			throw new ReglaNegocioException("El responsable es obligatorio", HttpStatus.BAD_REQUEST);
		}
		Responsable responsable = responsableRepository.findById(idResponsable)
				.orElseThrow(() -> new ReglaNegocioException("El responsable no existe", HttpStatus.BAD_REQUEST));
		if (!responsable.isActivo()) {
			throw new ReglaNegocioException("El responsable no está activo", HttpStatus.CONFLICT);
		}
		return responsable;
	}

	private void validarNumeroLibre(String numero, Integer idArea) {
		if (numero == null) {
			return;
		}
		boolean ocupado = idArea == null
				? areaRepository.existsByNumero(numero)
				: areaRepository.existsByNumeroAndIdAreaNot(numero, idArea);
		if (ocupado) {
			throw new ReglaNegocioException("Ya existe un área con ese número", HttpStatus.CONFLICT);
		}
	}

	private Area buscar(Integer id) {
		if (id == null) {
			throw new ReglaNegocioException("El área es obligatoria", HttpStatus.BAD_REQUEST);
		}
		return areaRepository.findById(id).orElseThrow(() -> new ModeloNotFoundException("Área no encontrada"));
	}

	private void marcarAuditoria(Area area) {
		area.setActualizadoEn(LocalDateTime.now());
		area.setActualizadoPor(auditoria.usuarioActual());
	}

	private String nombreValido(String nombre) {
		if (nombre == null || nombre.isBlank()) {
			throw new ReglaNegocioException("El nombre del área es obligatorio", HttpStatus.BAD_REQUEST);
		}
		String limpio = nombre.trim().replaceAll("\\s+", " ");
		if (limpio.length() > NOMBRE_MAXIMO) {
			throw new ReglaNegocioException("El nombre del área no puede superar los " + NOMBRE_MAXIMO + " caracteres",
					HttpStatus.BAD_REQUEST);
		}
		return limpio;
	}

	private String numeroValido(String numero) {
		if (numero == null || numero.isBlank()) {
			return null;
		}
		String limpio = numero.trim();
		if (limpio.length() > NUMERO_MAXIMO) {
			throw new ReglaNegocioException("El número del área no puede superar los " + NUMERO_MAXIMO + " caracteres",
					HttpStatus.BAD_REQUEST);
		}
		return limpio;
	}

	private AreaDTO aDto(Area area, List<Producto> productos) {
		AreaDTO dto = new AreaDTO();
		dto.setIdArea(area.getIdArea());
		dto.setNombre(area.getNombre());
		dto.setTipo(area.getTipo());
		dto.setNumero(area.getNumero());
		dto.setIdResponsable(area.getResponsable() == null ? null : area.getResponsable().getIdResponsable());
		dto.setResponsable(area.getResponsable() == null ? null : area.getResponsable().getNombre());
		dto.setActivo(area.isActivo());
		dto.setIdsProductos(productos.stream().map(Producto::getIdProducto).toList());
		dto.setActualizadoEn(area.getActualizadoEn());
		dto.setActualizadoPor(area.getActualizadoPor() == null ? null : area.getActualizadoPor().getUsuario());
		return dto;
	}
}
