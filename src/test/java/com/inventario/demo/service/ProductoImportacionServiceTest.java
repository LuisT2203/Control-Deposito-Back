package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import java.util.List;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import com.inventario.demo.Dto.ImportacionProductoDTO;
import com.inventario.demo.Dto.ResultadoImportacionProductoDTO;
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
class ProductoImportacionServiceTest {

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

	private ProductoImportacionService service;

	@BeforeEach
	void setUp() {
		service = new ProductoImportacionService(new ProductoExcelService(), productoRepository, ingresoRepository,
				loteRepository, movimientoRepository, auditoria);
		lenient().when(auditoria.exigirAdmin()).thenReturn(usuario());
		lenient().when(productoRepository.findAll()).thenReturn(List.of(existente()));
	}

	@Test
	void unaFilaValidaCreaProductoLoteYMovimiento() throws IOException {
		prepararGuardado();
		MockMultipartFile archivo = archivo(
				new String[] { "Guantes de nitrilo · caja x 100", "UND", "3", "No", "No", "Sí", "4", "25.50", "" });

		ResultadoImportacionProductoDTO resultado = service.confirmar(archivo);

		assertEquals(1, resultado.getProductos());
		assertEquals(new BigDecimal("4"), resultado.getUnidades());
		assertEquals(0, new BigDecimal("102.00").compareTo(resultado.getCostoTotal()));
		assertEquals(LocalDateHoy.hoy(), resultado.getFecha());

		ArgumentCaptor<Producto> producto = ArgumentCaptor.forClass(Producto.class);
		verify(productoRepository).save(producto.capture());
		assertEquals("Guantes de nitrilo · caja x 100", producto.getValue().getNombre());
		assertEquals(UnidadMedida.UND, producto.getValue().getUnidad());
		assertTrue(producto.getValue().isActivo());

		ArgumentCaptor<Lote> lote = ArgumentCaptor.forClass(Lote.class);
		verify(loteRepository).save(lote.capture());
		assertEquals(new BigDecimal("4"), lote.getValue().getCantidadInicial());
		assertEquals(0, new BigDecimal("25.50").compareTo(lote.getValue().getCostoUnitario()));

		ArgumentCaptor<Movimiento> movimiento = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(movimiento.capture());
		assertEquals(TipoMovimiento.INGRESO, movimiento.getValue().getTipo());
		assertEquals("Alta por Excel", movimiento.getValue().getObservacion());
		assertEquals(LocalDateHoy.hoy(), movimiento.getValue().getFecha());
	}

	@Test
	void unNombreExistenteSeRechaza() throws IOException {
		ImportacionProductoDTO previa = service.previsualizar(
				archivo(new String[] { "jabon liquido", "LT", "2", "Sí", "Sí", "Sí", "5", "10", "2027-05-31" }));

		assertTrue(previa.getFilas().get(0).getErrores().contains("Ya existe un producto con ese nombre"));
		assertFalse(previa.isPuedeConfirmar());
	}

	@Test
	void unaFilaRepetidaSeMarca() throws IOException {
		ImportacionProductoDTO previa = service.previsualizar(
				archivo(new String[] { "Alcohol en gel", "LT", "1", "No", "No", "Sí", "2", "8", "" },
						new String[] { "alcohol en gel", "LT", "1", "No", "No", "Sí", "3", "8", "" }));

		assertEquals(2, previa.getFilasConError());
		assertTrue(previa.getFilas().stream()
				.allMatch(fila -> fila.getErrores().contains("Producto repetido en el archivo")));
	}

	@Test
	void unaUnidadInvalidaSeMarca() throws IOException {
		ImportacionProductoDTO previa = service.previsualizar(
				archivo(new String[] { "Escoba nueva", "DOCENA", "1", "No", "No", "Sí", "2", "8", "" }));

		assertTrue(previa.getFilas().get(0).getErrores().stream().anyMatch(e -> e.startsWith("Unidad inválida")));
	}

	@Test
	void elCostoEsObligatorio() throws IOException {
		ImportacionProductoDTO previa = service.previsualizar(
				archivo(new String[] { "Escoba nueva", "UND", "1", "No", "No", "Sí", "2", "", "" }));

		assertTrue(previa.getFilas().get(0).getErrores().contains("Falta el costo unitario"));
	}

	@Test
	void elVencimientoEsObligatorioSiElProductoLoControla() throws IOException {
		ImportacionProductoDTO previa = service.previsualizar(
				archivo(new String[] { "Alcohol en gel", "LT", "1", "Sí", "No", "Sí", "2", "8", "" }));

		assertTrue(previa.getFilas().get(0).getErrores()
				.contains("El vencimiento es obligatorio para este producto"));
	}

	@Test
	void laCantidadDebeSerMayorQueCero() throws IOException {
		ImportacionProductoDTO previa = service.previsualizar(
				archivo(new String[] { "Escoba nueva", "UND", "1", "No", "No", "Sí", "0", "8", "" }));

		assertTrue(previa.getFilas().get(0).getErrores().contains("La cantidad debe ser mayor que cero"));
	}

	@Test
	void unArchivoCorruptoSeRechaza() {
		MockMultipartFile roto = new MockMultipartFile("archivo", "productos.xlsx", XLSX,
				"no es un excel".getBytes());

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.previsualizar(roto));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
	}

	@Test
	void noSeConfirmaConErrores() throws IOException {
		MockMultipartFile archivo = archivo(
				new String[] { "Escoba nueva", "UND", "1", "No", "No", "Sí", "0", "8", "" });

		ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
				() -> service.confirmar(archivo));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		verify(ingresoRepository, never()).save(any(Ingreso.class));
	}

	@Test
	void laPlantillaTieneLasColumnasYLasInstrucciones() throws IOException {
		byte[] bytes = service.plantilla();

		try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
			Sheet hoja = libro.getSheet("Productos");
			assertEquals("Nombre", hoja.getRow(0).getCell(0).getStringCellValue());
			assertEquals("Cantidad", hoja.getRow(0).getCell(6).getStringCellValue());
			assertEquals("Vencimiento", hoja.getRow(0).getCell(8).getStringCellValue());
			assertEquals("Instrucciones", libro.getSheetName(1));
			// La fila de encabezados tiene que verse: antes estaba con altura cero.
			assertTrue(hoja.getRow(0).getHeight() > 0);
			// Cada columna trae su ayuda y las listas evitan valores inválidos.
			assertNotNull(hoja.getRow(0).getCell(1).getCellComment());
			assertEquals(4, hoja.getDataValidations().size());
			assertTrue(hoja.getDataValidations().get(0).getValidationConstraint().getFormula1()
					.contains("COSTAL"));
			assertEquals("Ejemplo 1",
					libro.getSheet("Instrucciones").getRow(7).getCell(0).getStringCellValue());
		}
	}

	private void prepararGuardado() {
		when(ingresoRepository.save(any(Ingreso.class))).thenAnswer(invocacion -> {
			Ingreso ingreso = invocacion.getArgument(0);
			ingreso.setIdIngreso(7);
			return ingreso;
		});
		when(productoRepository.save(any(Producto.class))).thenAnswer(invocacion -> {
			Producto producto = invocacion.getArgument(0);
			producto.setIdProducto(50);
			return producto;
		});
		when(loteRepository.save(any(Lote.class))).thenAnswer(invocacion -> {
			Lote lote = invocacion.getArgument(0);
			lote.setIdLote(70);
			return lote;
		});
		when(movimientoRepository.save(any(Movimiento.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
	}

	private Producto existente() {
		Producto producto = new Producto();
		producto.setIdProducto(3);
		producto.setNombre("Jabón líquido");
		producto.setUnidad(UnidadMedida.LT);
		producto.setActivo(true);
		return producto;
	}

	private MockMultipartFile archivo(String[]... filas) throws IOException {
		try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
			Sheet hoja = libro.createSheet("Productos");
			Row encabezado = hoja.createRow(0);
			String[] titulos = { "Nombre", "Unidad", "Stock mínimo", "Controla vencimiento", "Una por área",
					"Activo", "Cantidad", "Costo unitario", "Vencimiento" };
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
			return new MockMultipartFile("archivo", "productos.xlsx", XLSX, salida.toByteArray());
		}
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

	/** La fecha del ingreso es la del sistema (RN32). */
	private static final class LocalDateHoy {
		static java.time.LocalDate hoy() {
			return java.time.LocalDate.now();
		}
	}
}
