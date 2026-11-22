package com.inventario.demo.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.inventario.demo.modelo.Producto;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Lee la plantilla del inventario inicial y genera la plantilla descargable
 * (RF11, ECUS-08). El archivo se reconoce por sus encabezados: Producto y
 * Cantidad son obligatorios; Costo unitario y Vencimiento, si están. Las filas
 * sin cantidad se omiten, así la plantilla puede venir con los 46 productos.
 */
@Service
public class InventarioInicialExcelService {

	private static final List<String> FORMATOS_FECHA = List.of("yyyy-MM-dd", "d/M/yyyy", "d-M-yyyy");

	/** Una fila tal como salió del Excel, antes de cruzarla con el catálogo. */
	public record FilaLeida(int numero, String producto, BigDecimal cantidad, BigDecimal costoUnitario,
			LocalDate fechaVencimiento, List<String> errores) {
	}

	private record Columnas(int filaEncabezado, int producto, int cantidad, int costo, int vencimiento) {
	}

	public List<FilaLeida> leer(MultipartFile archivo) {
		if (archivo == null || archivo.isEmpty()) {
			throw new ReglaNegocioException("El archivo es obligatorio", HttpStatus.BAD_REQUEST);
		}
		try (InputStream entrada = archivo.getInputStream(); Workbook libro = WorkbookFactory.create(entrada)) {
			Sheet hoja = libro.getSheetAt(0);
			DataFormatter formato = new DataFormatter(Locale.forLanguageTag("es-AR"));
			Columnas columnas = columnas(hoja, formato);
			List<FilaLeida> filas = new ArrayList<>();
			for (int indice = columnas.filaEncabezado() + 1; indice <= hoja.getLastRowNum(); indice++) {
				Row fila = hoja.getRow(indice);
				if (fila == null) {
					continue;
				}
				List<String> errores = new ArrayList<>();
				String producto = texto(fila.getCell(columnas.producto()), formato);
				BigDecimal cantidad = numero(fila.getCell(columnas.cantidad()), "Cantidad", errores);
				BigDecimal costo = numero(columnas.costo() < 0 ? null : fila.getCell(columnas.costo()),
						"Costo unitario", errores);
				LocalDate vencimiento = fecha(columnas.vencimiento() < 0 ? null
						: fila.getCell(columnas.vencimiento()), formato, errores);
				if (producto.isEmpty() && cantidad == null && costo == null && vencimiento == null) {
					continue;
				}
				filas.add(new FilaLeida(indice + 1, producto, cantidad, costo, vencimiento, errores));
			}
			return filas;
		} catch (ReglaNegocioException e) {
			throw e;
		} catch (Exception e) {
			throw new ReglaNegocioException(
					"No se pudo leer el archivo. Tiene que ser un Excel (.xlsx) con la plantilla.",
					HttpStatus.BAD_REQUEST);
		}
	}

	/** Plantilla con los productos activos; el usuario completa cantidad y costo. */
	public byte[] plantilla(List<Producto> productos) {
		try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
			Sheet hoja = libro.createSheet("Inventario inicial");
			CellStyle cabecera = cabecera(libro);
			CellStyle fechaEstilo = libro.createCellStyle();
			fechaEstilo.setDataFormat(libro.createDataFormat().getFormat("yyyy-mm-dd"));

			String[] titulos = { "N°", "Producto", "Unidad", "Cantidad", "Costo unitario", "Vencimiento",
					"Controla vencimiento" };
			Row filaTitulos = hoja.createRow(0);
			for (int columna = 0; columna < titulos.length; columna++) {
				texto(filaTitulos, columna, titulos[columna], cabecera);
			}

			int fila = 1;
			for (Producto producto : productos) {
				Row row = hoja.createRow(fila);
				numero(row, 0, fila);
				texto(row, 1, producto.getNombre(), null);
				texto(row, 2, producto.getUnidad() == null ? "" : producto.getUnidad().name(), null);
				row.createCell(3);
				row.createCell(4);
				row.createCell(5).setCellStyle(fechaEstilo);
				texto(row, 6, producto.isControlaVencimiento() ? "Sí" : "No", null);
				fila++;
			}

			for (int columna = 0; columna < titulos.length; columna++) {
				hoja.autoSizeColumn(columna);
			}
			hoja.createFreezePane(0, 1);

			Sheet instrucciones = libro.createSheet("Instrucciones");
			String[] textos = {
					"Cómo cargar el inventario inicial",
					"1. Completá la Cantidad de cada producto. Las filas sin cantidad se omiten.",
					"2. Completá el Costo unitario; se usa para valorizar el lote de apertura.",
					"3. Si el producto controla vencimiento, la fecha es obligatoria (AAAA-MM-DD).",
					"4. No repitas un producto: la carga se rechaza si hay filas repetidas.",
					"5. Guardá el archivo y subilo en la pantalla de Inventario inicial.",
					"6. La fecha de la carga la elegís en la pantalla y puede ser pasada.",
					"7. El inventario inicial se carga una sola vez: después se usan ingresos comunes." };
			for (int indice = 0; indice < textos.length; indice++) {
				Row row = instrucciones.createRow(indice);
				texto(row, 0, textos[indice], indice == 0 ? cabecera : null);
			}
			instrucciones.setColumnWidth(0, 110 * 256);

			libro.write(salida);
			return salida.toByteArray();
		} catch (IOException e) {
			throw new IllegalStateException("No se pudo generar la plantilla del inventario inicial", e);
		}
	}

	private Columnas columnas(Sheet hoja, DataFormatter formato) {
		int ultima = Math.min(hoja.getLastRowNum(), 30);
		for (int indice = 0; indice <= ultima; indice++) {
			Row fila = hoja.getRow(indice);
			if (fila == null) {
				continue;
			}
			int producto = -1;
			int cantidad = -1;
			int costo = -1;
			int vencimiento = -1;
			for (Cell celda : fila) {
				String titulo = normalizar(formato.formatCellValue(celda));
				if (producto < 0 && (titulo.equals("producto") || titulo.equals("articulo"))) {
					producto = celda.getColumnIndex();
				} else if (cantidad < 0 && titulo.equals("cantidad")) {
					cantidad = celda.getColumnIndex();
				} else if (costo < 0 && titulo.startsWith("costo")) {
					costo = celda.getColumnIndex();
				} else if (vencimiento < 0 && titulo.contains("vencimiento")) {
					vencimiento = celda.getColumnIndex();
				}
			}
			if (producto >= 0 && cantidad >= 0) {
				return new Columnas(indice, producto, cantidad, costo, vencimiento);
			}
		}
		throw new ReglaNegocioException(
				"No se encontró la fila de encabezados con Producto y Cantidad", HttpStatus.BAD_REQUEST);
	}

	private String texto(Cell celda, DataFormatter formato) {
		if (celda == null) {
			return "";
		}
		return formato.formatCellValue(celda).trim();
	}

	private BigDecimal numero(Cell celda, String campo, List<String> errores) {
		if (celda == null) {
			return null;
		}
		CellType tipo = celda.getCellType() == CellType.FORMULA ? celda.getCachedFormulaResultType()
				: celda.getCellType();
		if (tipo == CellType.BLANK) {
			return null;
		}
		if (tipo == CellType.NUMERIC) {
			return BigDecimal.valueOf(celda.getNumericCellValue());
		}
		if (tipo == CellType.STRING) {
			String valor = celda.getStringCellValue().trim();
			if (valor.isEmpty()) {
				return null;
			}
			try {
				return new BigDecimal(valor.replace(",", "."));
			} catch (NumberFormatException e) {
				errores.add(campo + " inválido");
				return null;
			}
		}
		errores.add(campo + " inválido");
		return null;
	}

	private LocalDate fecha(Cell celda, DataFormatter formato, List<String> errores) {
		if (celda == null) {
			return null;
		}
		if (celda.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(celda)) {
			return celda.getLocalDateTimeCellValue().toLocalDate();
		}
		String valor = formato.formatCellValue(celda).trim();
		if (valor.isEmpty()) {
			return null;
		}
		for (String patron : FORMATOS_FECHA) {
			try {
				return LocalDate.parse(valor, DateTimeFormatter.ofPattern(patron));
			} catch (DateTimeParseException ignored) {
				// Se prueba el siguiente formato.
			}
		}
		errores.add("Fecha de vencimiento inválida");
		return null;
	}

	private String normalizar(String texto) {
		String sinAcentos = Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "");
		return sinAcentos.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
	}

	private void texto(Row row, int columna, String valor, CellStyle estilo) {
		Cell celda = row.createCell(columna);
		celda.setCellValue(valor == null ? "" : valor);
		if (estilo != null) {
			celda.setCellStyle(estilo);
		}
	}

	private void numero(Row row, int columna, int valor) {
		row.createCell(columna).setCellValue(valor);
	}

	private CellStyle cabecera(XSSFWorkbook libro) {
		CellStyle estilo = libro.createCellStyle();
		Font fuente = libro.createFont();
		fuente.setBold(true);
		estilo.setFont(fuente);
		estilo.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
		estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
		return estilo;
	}
}
