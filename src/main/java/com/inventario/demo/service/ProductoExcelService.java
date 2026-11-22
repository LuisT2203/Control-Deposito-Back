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

import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.utils.ReglaNegocioException;

/**
 * Lee la plantilla de alta de productos y genera la plantilla descargable (W2).
 * Cada fila trae la ficha y su stock inicial: cantidad, costo y vencimiento. El
 * archivo se reconoce por sus encabezados; las filas vacías se ignoran.
 */
@Service
public class ProductoExcelService {

	private static final List<String> FORMATOS_FECHA = List.of("yyyy-MM-dd", "d/M/yyyy", "d-M-yyyy");

	/** Una fila tal como salió del Excel, antes de validarla contra la base. */
	public record FilaLeida(int numero, String nombre, String unidad, BigDecimal stockMinimo,
			Boolean controlaVencimiento, Boolean unaPorArea, Boolean activo, BigDecimal cantidad,
			BigDecimal costoUnitario, LocalDate fechaVencimiento, List<String> errores) {
	}

	private record Columnas(int filaEncabezado, int nombre, int unidad, int stockMinimo,
			int controlaVencimiento, int unaPorArea, int activo, int cantidad, int costo, int vencimiento) {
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
				String nombre = texto(fila.getCell(columnas.nombre()), formato);
				String unidad = texto(fila.getCell(columnas.unidad()), formato);
				BigDecimal stockMinimo = numero(fila.getCell(columnas.stockMinimo()), "Stock mínimo", errores);
				Boolean controla = booleano(fila.getCell(columnas.controlaVencimiento()), "Controla vencimiento",
						errores);
				Boolean unaPorArea = booleano(fila.getCell(columnas.unaPorArea()), "Una por área", errores);
				Boolean activo = booleano(fila.getCell(columnas.activo()), "Activo", errores);
				BigDecimal cantidad = numero(fila.getCell(columnas.cantidad()), "Cantidad", errores);
				BigDecimal costo = numero(fila.getCell(columnas.costo()), "Costo unitario", errores);
				LocalDate vencimiento = fecha(fila.getCell(columnas.vencimiento()), formato, errores);

				boolean vacia = nombre.isEmpty() && unidad.isEmpty() && cantidad == null && costo == null
						&& stockMinimo == null && vencimiento == null;
				if (vacia) {
					continue;
				}
				filas.add(new FilaLeida(indice + 1, nombre, unidad, stockMinimo, controla, unaPorArea, activo,
						cantidad, costo, vencimiento, errores));
			}
			return filas;
		} catch (ReglaNegocioException e) {
			throw e;
		} catch (Exception e) {
			throw new ReglaNegocioException(
					"No se pudo leer el archivo. Tiene que ser un Excel (.xlsx) con la plantilla de productos.",
					HttpStatus.BAD_REQUEST);
		}
	}

	public byte[] plantilla() {
		try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
			Sheet hoja = libro.createSheet("Productos");
			CellStyle cabecera = cabecera(libro);
			CellStyle fechaEstilo = libro.createCellStyle();
			fechaEstilo.setDataFormat(libro.createDataFormat().getFormat("yyyy-mm-dd"));

			String[] titulos = { "Nombre", "Unidad", "Stock mínimo", "Controla vencimiento", "Una por área",
					"Activo", "Cantidad", "Costo unitario", "Vencimiento" };
			Row filaTitulos = hoja.createRow(0);
			for (int columna = 0; columna < titulos.length; columna++) {
				texto(filaTitulos, columna, titulos[columna], cabecera);
			}
			hoja.createFreezePane(0, 1);
			for (int columna = 0; columna < titulos.length; columna++) {
				hoja.setColumnWidth(columna, 20 * 256);
			}
			hoja.setColumnWidth(0, 46 * 256);
			hoja.getRow(0).setHeight((short) 0);
			// Deja la columna de vencimiento lista para escribir una fecha.
			for (int fila = 1; fila <= 50; fila++) {
				Row row = hoja.createRow(fila);
				for (int columna = 0; columna < titulos.length; columna++) {
					row.createCell(columna);
				}
				row.getCell(8).setCellStyle(fechaEstilo);
			}

			Sheet instrucciones = libro.createSheet("Instrucciones");
			String[] textos = {
					"Cómo dar de alta productos desde Excel",
					"1. Una fila por producto nuevo. El Nombre es el identificador: no puede repetirse con uno existente.",
					"2. Unidad: UND, KG, LT, GALON o COSTAL.",
					"3. Stock mínimo: en 0 significa «sin control» y no genera alerta.",
					"4. Controla vencimiento y Una por área: Sí o No. Activo: Sí o No (vacío = Sí).",
					"5. Cantidad: mayor que cero. Costo unitario: puede ser 0.",
					"6. Vencimiento: obligatorio si el producto controla vencimiento. Formato AAAA-MM-DD.",
					"7. Cada fila crea el producto, un ingreso con fecha de hoy y su lote inicial.",
					"8. Ejemplo de fila:",
					"   Jabón líquido de manos · botella x 4 L | LT | 2 | Sí | Sí | Sí | 5 | 10.00 | 2027-05-31" };
			for (int indice = 0; indice < textos.length; indice++) {
				Row row = instrucciones.createRow(indice);
				texto(row, 0, textos[indice], indice == 0 ? cabecera : null);
			}
			instrucciones.setColumnWidth(0, 120 * 256);

			libro.write(salida);
			return salida.toByteArray();
		} catch (IOException e) {
			throw new IllegalStateException("No se pudo generar la plantilla de productos", e);
		}
	}

	private Columnas columnas(Sheet hoja, DataFormatter formato) {
		int ultima = Math.min(hoja.getLastRowNum(), 30);
		for (int indice = 0; indice <= ultima; indice++) {
			Row fila = hoja.getRow(indice);
			if (fila == null) {
				continue;
			}
			int nombre = -1;
			int unidad = -1;
			int stockMinimo = -1;
			int controla = -1;
			int unaPorArea = -1;
			int activo = -1;
			int cantidad = -1;
			int costo = -1;
			int vencimiento = -1;
			for (Cell celda : fila) {
				String titulo = normalizar(formato.formatCellValue(celda));
				if (nombre < 0 && (titulo.equals("nombre") || titulo.equals("producto")
						|| titulo.equals("articulo"))) {
					nombre = celda.getColumnIndex();
				} else if (unidad < 0 && titulo.equals("unidad")) {
					unidad = celda.getColumnIndex();
				} else if (stockMinimo < 0 && titulo.startsWith("stock")) {
					stockMinimo = celda.getColumnIndex();
				} else if (controla < 0 && titulo.contains("controla")) {
					controla = celda.getColumnIndex();
				} else if (unaPorArea < 0 && titulo.contains("por area")) {
					unaPorArea = celda.getColumnIndex();
				} else if (activo < 0 && titulo.equals("activo")) {
					activo = celda.getColumnIndex();
				} else if (cantidad < 0 && titulo.equals("cantidad")) {
					cantidad = celda.getColumnIndex();
				} else if (costo < 0 && titulo.startsWith("costo")) {
					costo = celda.getColumnIndex();
				} else if (vencimiento < 0 && titulo.contains("vencimiento")) {
					vencimiento = celda.getColumnIndex();
				}
			}
			if (nombre >= 0 && cantidad >= 0) {
				return new Columnas(indice, nombre, unidad, stockMinimo, controla, unaPorArea, activo,
						cantidad, costo, vencimiento);
			}
		}
		throw new ReglaNegocioException(
				"No se encontró la fila de encabezados con Nombre y Cantidad", HttpStatus.BAD_REQUEST);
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

	/**
	 * Acepta Sí/No, 1/0 y true/false. Una celda vacía devuelve null para que la
	 * validación aplique el valor por defecto de cada columna.
	 */
	private Boolean booleano(Cell celda, String campo, List<String> errores) {
		String valor = normalizar(celda == null ? "" : new DataFormatter(Locale.ROOT).formatCellValue(celda));
		if (valor.isEmpty()) {
			return null;
		}
		if (valor.equals("si") || valor.equals("s") || valor.equals("1") || valor.equals("true")
				|| valor.equals("x")) {
			return Boolean.TRUE;
		}
		if (valor.equals("no") || valor.equals("n") || valor.equals("0") || valor.equals("false")) {
			return Boolean.FALSE;
		}
		errores.add(campo + " inválido (usá Sí o No)");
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
		errores.add("Vencimiento inválido (AAAA-MM-DD)");
		return null;
	}

	public static String normalizar(String texto) {
		String sinAcentos = Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "");
		return sinAcentos.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
	}

	public static UnidadMedida unidad(String valor, List<String> errores) {
		String limpio = normalizar(valor);
		if (limpio.isEmpty()) {
			errores.add("Falta la unidad");
			return null;
		}
		try {
			return UnidadMedida.valueOf(limpio.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			errores.add("Unidad inválida (UND, KG, LT, GALON, COSTAL)");
			return null;
		}
	}

	private void texto(Row row, int columna, String valor, CellStyle estilo) {
		Cell celda = row.createCell(columna);
		celda.setCellValue(valor == null ? "" : valor);
		if (estilo != null) {
			celda.setCellStyle(estilo);
		}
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
