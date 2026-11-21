package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.inventario.demo.Dto.IngresoDTO;
import com.inventario.demo.Dto.LineaIngresoDTO;
import com.inventario.demo.interfaces.IngresoRepository;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfaces.UsuarioRepository;
import com.inventario.demo.modelo.Ingreso;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

@ExtendWith(MockitoExtension.class)
class IngresoServiceTest {

	@Mock
	private IngresoRepository ingresoRepository;
	@Mock
	private LoteRepository loteRepository;
	@Mock
	private MovimientoRepository movimientoRepository;
	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private AuditoriaService auditoria;
	@Mock
	private UsuarioRepository usuarioRepository;

	private IngresoService service;

	@BeforeEach
	void setUp() {
		service = new IngresoService(ingresoRepository, loteRepository, movimientoRepository,
				productoRepository, auditoria);
		autenticar("hermana", "ROLE_ADMIN");
	}

	@AfterEach
	void limpiar() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void todoIngresoConVencimientoCreaLote_rn15() {
		prepararAdmin();
		when(productoRepository.findById(3)).thenReturn(Optional.of(producto(3, "Jabón líquido", true, true)));
		prepararGuardado();

		LocalDate vence = LocalDate.now().plusMonths(6);
		IngresoDTO respuesta = service.registrar(ingreso(linea(3, "5", "800", vence)));

		ArgumentCaptor<Lote> captor = ArgumentCaptor.forClass(Lote.class);
		verify(loteRepository).save(captor.capture());
		Lote lote = captor.getValue();
		assertEquals(vence, lote.getFechaVencimiento());
		assertEquals(new BigDecimal("5"), lote.getCantidadInicial());
		assertEquals(new BigDecimal("800"), lote.getCostoUnitario());
		assertEquals(1, respuesta.getLotes().size());
		assertEquals("Jabón líquido", respuesta.getLotes().get(0).getProducto());
	}

	@Test
	void ingresoDeProductoConVencimientoSinFechaEsRechazado_rn15() {
		prepararAdmin();
		when(productoRepository.findById(3)).thenReturn(Optional.of(producto(3, "Jabón líquido", true, true)));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(ingreso(linea(3, "5", "800", null))));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(loteRepository, never()).save(any(Lote.class));
	}

	@Test
	void ingresoSinCostoEsRechazado_rn21() {
		prepararAdmin();
		when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "Papel higiénico", true, false)));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(ingreso(linea(1, "10", null, null))));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(loteRepository, never()).save(any(Lote.class));
	}

	@Test
	void laFechaLaPoneElSistema_rn32() {
		prepararAdmin();
		when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "Papel higiénico", true, false)));
		prepararGuardado();

		IngresoDTO dto = ingreso(linea(1, "10", "150", null));
		dto.setFecha(LocalDate.of(2020, 1, 1));

		IngresoDTO respuesta = service.registrar(dto);

		assertEquals(LocalDate.now(), respuesta.getFecha());
		ArgumentCaptor<Ingreso> captor = ArgumentCaptor.forClass(Ingreso.class);
		verify(ingresoRepository).save(captor.capture());
		assertEquals(LocalDate.now(), captor.getValue().getFecha());
	}

	@Test
	void elIngresoDejaUnMovimientoPorLinea_rn01() {
		prepararAdmin();
		when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "Papel higiénico", true, false)));
		when(productoRepository.findById(2)).thenReturn(Optional.of(producto(2, "Papel toalla", true, false)));
		prepararGuardado();

		service.registrar(ingreso(linea(1, "10", "150", null), linea(2, "4", "300", null)));

		ArgumentCaptor<Movimiento> captor = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository, org.mockito.Mockito.times(2)).save(captor.capture());
		List<Movimiento> movimientos = captor.getAllValues();
		assertEquals(TipoMovimiento.INGRESO, movimientos.get(0).getTipo());
		assertEquals(new BigDecimal("10"), movimientos.get(0).getCantidad());
		assertEquals(new BigDecimal("300"), movimientos.get(1).getCostoUnitario());
		assertNull(movimientos.get(1).getArea());
	}

	@Test
	void usuarioComunNoPuedeRegistrarIngreso_d36() {
		IngresoService conAuditoriaReal = new IngresoService(ingresoRepository, loteRepository,
				movimientoRepository, productoRepository, new AuditoriaService(usuarioRepository));
		autenticar("mary", "ROLE_USER");

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> conAuditoriaReal.registrar(ingreso(linea(1, "10", "150", null))));

		assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
		verify(ingresoRepository, never()).save(any(Ingreso.class));
	}

	@Test
	void noSeIngresaUnProductoDadoDeBaja() {
		prepararAdmin();
		when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "Papel higiénico", false, false)));

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.registrar(ingreso(linea(1, "10", "150", null))));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		verify(ingresoRepository, never()).save(any(Ingreso.class));
	}

	@Test
	void elDetalleTraeLosLotesDelIngreso_rf09() {
		Ingreso ingreso = new Ingreso();
		ingreso.setIdIngreso(7);
		ingreso.setFecha(LocalDate.now());
		ingreso.setUsuario(usuario("hermana"));
		ingreso.setObservacion("Factura 0042");
		when(ingresoRepository.findById(7)).thenReturn(Optional.of(ingreso));
		Producto papel = producto(1, "Papel higiénico", true, false);
		Lote lote = new Lote();
		lote.setIdLote(3);
		lote.setProducto(papel);
		lote.setIngreso(ingreso);
		lote.setCantidadInicial(new BigDecimal("10"));
		lote.setCostoUnitario(new BigDecimal("150"));
		when(loteRepository.findByIngresoIdIngresoOrderByIdLoteAsc(7)).thenReturn(List.of(lote));

		IngresoDTO detalle = service.detalle(7);

		assertEquals(7, detalle.getIdIngreso());
		assertEquals("hermana", detalle.getUsuario());
		assertEquals("Factura 0042", detalle.getObservacion());
		assertEquals(1, detalle.getLotes().size());
		assertEquals("Papel higiénico", detalle.getLotes().get(0).getProducto());
		assertEquals(new BigDecimal("10"), detalle.getLotes().get(0).getCantidad());
	}

	private void prepararAdmin() {
		when(auditoria.exigirAdmin()).thenReturn(usuario("hermana"));
	}

	private void prepararGuardado() {
		when(ingresoRepository.save(any(Ingreso.class))).thenAnswer(i -> {
			Ingreso ingreso = i.getArgument(0);
			ingreso.setIdIngreso(1);
			return ingreso;
		});
		when(loteRepository.save(any(Lote.class))).thenAnswer(i -> {
			Lote lote = i.getArgument(0);
			lote.setIdLote(1);
			return lote;
		});
	}

	private IngresoDTO ingreso(LineaIngresoDTO... lineas) {
		IngresoDTO dto = new IngresoDTO();
		dto.setLineas(List.of(lineas));
		return dto;
	}

	private LineaIngresoDTO linea(int idProducto, String cantidad, String costo, LocalDate vencimiento) {
		LineaIngresoDTO linea = new LineaIngresoDTO();
		linea.setIdProducto(idProducto);
		linea.setCantidad(cantidad == null ? null : new BigDecimal(cantidad));
		linea.setCostoUnitario(costo == null ? null : new BigDecimal(costo));
		linea.setFechaVencimiento(vencimiento);
		return linea;
	}

	private Producto producto(int id, String nombre, boolean activo, boolean controlaVencimiento) {
		Producto producto = new Producto();
		producto.setIdProducto(id);
		producto.setNombre(nombre);
		producto.setUnidad(UnidadMedida.UND);
		producto.setStockMinimo(BigDecimal.ONE);
		producto.setActivo(activo);
		producto.setControlaVencimiento(controlaVencimiento);
		return producto;
	}

	private Usuario usuario(String nombre) {
		Usuario usuario = new Usuario();
		usuario.setUsuario(nombre);
		usuario.setClave("HASH");
		usuario.setEstado(true);
		return usuario;
	}

	private void autenticar(String nombre, String rol) {
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(nombre, "x",
				List.of(new SimpleGrantedAuthority(rol))));
	}
}
