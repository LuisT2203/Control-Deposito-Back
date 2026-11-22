package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.inventario.demo.Dto.ImportacionInventarioDTO;
import com.inventario.demo.Dto.IngresoDTO;
import com.inventario.demo.interfaces.IngresoRepository;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.modelo.Ingreso;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.Rol;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

@ExtendWith(MockitoExtension.class)
class InventarioInicialServiceTest {

	private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private IngresoRepository ingresoRepository;
	@Mock
	private LoteRepository loteRepository;
	@Mock
	private MovimientoRepository movimientoRepository;
	@Mock
	private AuditoriaService auditoria;

	private InventarioInicialService service;
	private Producto papel;
	private Producto jabon;

	@BeforeEach
	void setUp() {
		service = new InventarioInicialService(new InventarioInicialExcelService(), productoRepository,
				ingresoRepository, loteRepository, movimientoRepository, auditoria);
		papel = producto(1, "Papel higiénico", UnidadMedida.UND, false);
		jabon = producto(3, "Jabón líquido", UnidadMedida.LT, true);
		Producto escoba = producto(24, "Escobas", UnidadMedida.UND, false);
		lenient().when(auditoria.exigirAdmin()).thenReturn(usuario());
		lenient().when(productoRepository.findByActivoTrueOrderByNombreAsc())
				.thenReturn(List.of(papel, jabon, escoba));
		lenient().when(ingresoRepository.existsByEsInicialTrue()).thenReturn(false);
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("hermana", "x",
				List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
	}

	@AfterEach
	void limpiar() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void filaDuplicadaSeMarca() throws IOException {
		MockMultipartFile archivo = archivo(
				new String[] { "Papel higiénico", "2", "100", "" },
				new String[] { "Papel higiénico", "3", "100", "" });

		ImportacionInventarioDTO previa = service.previsualizar(archivo);

		assertEquals(2, previa.getFilas().size());
		assertTrue(previa.getFilas().stream()
				.allMatch(fila -> fila.getErrores().contains("Producto repetido")));
		assertEquals(2, previa.getFilasConError());
		assertFalse(previa.isPuedeConfirmar());
	}

	@Test
	void productoInexistenteSeMarca() throws IOException {
		MockMultipartFile archivo = archivo(new String[] { "Producto fantasma", "1", "100", "" });

		ImportacionInventarioDTO previa = service.previsualizar(archivo);

		assertEquals(1, previa.getFilas().size());
		assertTrue(previa.getFilas().get(0).getErrores().contains("El producto no existe en el catálogo"));
		assertFalse(previa.isPuedeConfirmar());
	}

	@Test
	void noPermiteDosInventariosIniciales() throws IOException {
		when(ingresoRepository.existsByEsInicialTrue()).thenReturn(true);
		MockMultipartFile archivo = archivo(new String[] { "Papel higiénico", "2", "100", "" });

		ImportacionInventarioDTO previa = service.previsualizar(archivo);

		assertTrue(previa.isHayInventarioInicial());
		assertFalse(previa.isPuedeConfirmar());
		assertTrue(previa.getMensaje().contains("Ya existe"));
		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.confirmar(archivo, LocalDate.now()));
		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		verify(ingresoRepository, never()).saveAndFlush(any(Ingreso.class));
	}

	@Test
	void elInventarioInicialAdmiteFechaPasada_rn32() throws IOException {
		prepararGuardado();
		MockMultipartFile archivo = archivo(new String[] { "Papel higiénico", "144", "10", "" });
		LocalDate pasada = LocalDate.of(2026, 5, 31);

		IngresoDTO respuesta = service.confirmar(archivo, pasada);

		assertEquals(pasada, respuesta.getFecha());
		assertTrue(respuesta.isEsInicial());
		assertEquals(1, respuesta.getLotes().size());
		assertEquals(new BigDecimal("144"), respuesta.getLotes().get(0).getCantidad());

		ArgumentCaptor<Ingreso> ingreso = ArgumentCaptor.forClass(Ingreso.class);
		verify(ingresoRepository).saveAndFlush(ingreso.capture());
		assertEquals(pasada, ingreso.getValue().getFecha());
		assertTrue(ingreso.getValue().isEsInicial());
		assertEquals("Inventario inicial", ingreso.getValue().getObservacion());

		ArgumentCaptor<Movimiento> movimiento = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(movimiento.capture());
		assertEquals(TipoMovimiento.INGRESO, movimiento.getValue().getTipo());
		assertEquals(pasada, movimiento.getValue().getFecha());
		assertEquals(new BigDecimal("10"), movimiento.getValue().getCostoUnitario());
	}

	@Test
	void elVencimientoEsObligatorioSiElProductoLoControla() throws IOException {
		ImportacionInventarioDTO sinFecha = service.previsualizar(
				archivo(new String[] { "Jabón líquido", "5", "800", "" }));
		assertTrue(sinFecha.getFilas().get(0).getErrores().contains("El vencimiento es obligatorio para este producto"));
		assertFalse(sinFecha.isPuedeConfirmar());

		ImportacionInventarioDTO conFecha = service.previsualizar(
				archivo(new String[] { "Jabón líquido", "5", "800", "2027-12-31" }));
		assertTrue(conFecha.getFilas().get(0).getErrores().isEmpty());
		assertTrue(conFecha.isPuedeConfirmar());
	}

	@Test
	void lasFilasSinCantidadSeOmiten() throws IOException {
		ImportacionInventarioDTO previa = service.previsualizar(
				archivo(new String[] { "Papel higiénico", "", "100", "" }));

		assertTrue(previa.getFilas().isEmpty());
		assertEquals(0, previa.getTotalFilas());
		assertFalse(previa.isPuedeConfirmar());
		assertTrue(previa.getMensaje().contains("no tiene filas con cantidad"));
	}

	@Test
	void elCostoEsObligatorio() throws IOException {
		ImportacionInventarioDTO previa = service.previsualizar(
				archivo(new String[] { "Papel higiénico", "2", "", "" }));

		assertTrue(previa.getFilas().get(0).getErrores().contains("Falta el costo unitario"));
		assertFalse(previa.isPuedeConfirmar());
	}

	@Test
	void noSeConfirmaConErrores() throws IOException {
		MockMultipartFile archivo = archivo(
				new String[] { "Papel higiénico", "2", "100", "" },
				new String[] { "Papel higiénico", "3", "100", "" });

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.confirmar(archivo, LocalDate.now()));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(ingresoRepository, never()).saveAndFlush(any(Ingreso.class));
	}

	@Test
	void laFechaFuturaSeRechaza() throws IOException {
		MockMultipartFile archivo = archivo(new String[] { "Papel higiénico", "2", "100", "" });

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.confirmar(archivo, LocalDate.now().plusDays(1)));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(ingresoRepository, never()).saveAndFlush(any(Ingreso.class));
	}

	@Test
	void laPlantillaTieneLosProductosYLasColumnas() throws IOException {
		byte[] bytes = service.plantilla();

		try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
			Sheet hoja = libro.getSheetAt(0);
			assertEquals("Producto", hoja.getRow(0).getCell(1).getStringCellValue());
			assertEquals("Cantidad", hoja.getRow(0).getCell(3).getStringCellValue());
			assertEquals("Costo unitario", hoja.getRow(0).getCell(4).getStringCellValue());
			assertEquals("Papel higiénico", hoja.getRow(1).getCell(1).getStringCellValue());
			assertEquals(3, hoja.getLastRowNum());
		}
	}

	private void prepararGuardado() {
		when(ingresoRepository.saveAndFlush(any(Ingreso.class))).thenAnswer(invocacion -> {
			Ingreso ingreso = invocacion.getArgument(0);
			ingreso.setIdIngreso(1);
			return ingreso;
		});
		when(loteRepository.save(any(Lote.class))).thenAnswer(invocacion -> {
			Lote lote = invocacion.getArgument(0);
			lote.setIdLote(10);
			return lote;
		});
		when(movimientoRepository.save(any(Movimiento.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
		when(productoRepository.findById(1)).thenReturn(Optional.of(papel));
	}

	private MockMultipartFile archivo(String[]... filas) throws IOException {
		try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
			Sheet hoja = libro.createSheet("Inventario inicial");
			Row encabezado = hoja.createRow(0);
			String[] titulos = { "Producto", "Cantidad", "Costo unitario", "Vencimiento" };
			for (int columna = 0; columna < titulos.length; columna++) {
				encabezado.createCell(columna).setCellValue(titulos[columna]);
			}
			for (int indice = 0; indice < filas.length; indice++) {
				Row fila = hoja.createRow(indice + 1);
				for (int columna = 0; columna < filas[indice].length; columna++) {
					String valor = filas[indice][columna];
					if (valor != null && !valor.isBlank()) {
						fila.createCell(columna).setCellValue(valor);
					}
				}
			}
			libro.write(salida);
			return new MockMultipartFile("archivo", "inventario.xlsx", XLSX, salida.toByteArray());
		}
	}

	private Producto producto(int id, String nombre, UnidadMedida unidad, boolean controlaVencimiento) {
		Producto producto = new Producto();
		producto.setIdProducto(id);
		producto.setNombre(nombre);
		producto.setUnidad(unidad);
		producto.setControlaVencimiento(controlaVencimiento);
		producto.setActivo(true);
		return producto;
	}

	private Usuario usuario() {
		Rol rol = new Rol();
		rol.setNombreRol("ADMIN");
		Usuario usuario = new Usuario();
		usuario.setId(1);
		usuario.setUsuario("hermana");
		usuario.setRol(rol);
		return usuario;
	}
}
