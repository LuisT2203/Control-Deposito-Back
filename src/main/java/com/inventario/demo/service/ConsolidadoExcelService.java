package com.inventario.demo.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import com.inventario.demo.Dto.ConsolidadoAreaDTO;
import com.inventario.demo.Dto.ConsolidadoDTO;
import com.inventario.demo.Dto.ConsolidadoProductoDTO;

/**
 * Arma el Excel del consolidado (RF19). No guarda nada: recibe el mismo DTO que
 * la pantalla y escribe las dos tablas en una hoja.
 */
@Service
public class ConsolidadoExcelService {

	private static final String[] COLUMNAS_PRODUCTO = { "Producto", "Unidad", "Entregado", "Devuelto",
			"Neto", "Costo", "Neto mes anterior", "Variación", "Variación %" };
	private static final String[] COLUMNAS_AREA = { "Área", "Entregado", "Devuelto", "Cantidad neta",
			"Días promedio", "Períodos cerrados" };

	public byte[] generar(ConsolidadoDTO consolidado) {
		try (XSSFWorkbook libro = new XSSFWorkbook();
				ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
			Sheet hoja = libro.createSheet("Consolidado");
			CellStyle titulo = estilo(libro, true, 14);
			CellStyle cabecera = cabecera(libro);
			int fila = 0;

			fila = titulo(hoja, fila, "Consolidado " + consolidado.getMes(), titulo);
			fila++;

			Row etiquetas = hoja.createRow(fila++);
			texto(etiquetas, 0, "Gasto del mes", cabecera);
			texto(etiquetas, 1, "Entregado", cabecera);
			texto(etiquetas, 2, "Devuelto", cabecera);
			texto(etiquetas, 3, "Neto", cabecera);
			texto(etiquetas, 4, "Entregas", cabecera);
			Row totales = hoja.createRow(fila++);
			numero(totales, 0, consolidado.getTotalGasto());
			numero(totales, 1, consolidado.getTotalEntregado());
			numero(totales, 2, consolidado.getTotalDevuelto());
			numero(totales, 3, consolidado.getTotalNeto());
			numero(totales, 4, consolidado.getEntregas());
			fila++;

			fila = titulo(hoja, fila, "Por producto", titulo);
			Row cabProductos = hoja.createRow(fila++);
			for (int columna = 0; columna < COLUMNAS_PRODUCTO.length; columna++) {
				texto(cabProductos, columna, COLUMNAS_PRODUCTO[columna], cabecera);
			}
			for (ConsolidadoProductoDTO producto : consolidado.getProductos()) {
				Row row = hoja.createRow(fila++);
				texto(row, 0, producto.getProducto(), null);
				texto(row, 1, producto.getUnidad() == null ? "" : producto.getUnidad().name(), null);
				numero(row, 2, producto.getEntregado());
				numero(row, 3, producto.getDevuelto());
				numero(row, 4, producto.getNeto());
				numero(row, 5, producto.getCosto());
				numero(row, 6, producto.getNetoMesAnterior());
				numero(row, 7, producto.getVariacion());
				numero(row, 8, producto.getVariacionPorcentaje());
			}
			fila++;

			fila = titulo(hoja, fila, "Por área", titulo);
			Row cabAreas = hoja.createRow(fila++);
			for (int columna = 0; columna < COLUMNAS_AREA.length; columna++) {
				texto(cabAreas, columna, COLUMNAS_AREA[columna], cabecera);
			}
			for (ConsolidadoAreaDTO area : consolidado.getAreas()) {
				Row row = hoja.createRow(fila++);
				texto(row, 0, area.getArea(), null);
				numero(row, 1, area.getEntregado());
				numero(row, 2, area.getDevuelto());
				numero(row, 3, area.getCantidad());
				numero(row, 4, area.getDiasPromedio());
				numero(row, 5, area.getPeriodos());
			}

			for (int columna = 0; columna < COLUMNAS_PRODUCTO.length; columna++) {
				hoja.autoSizeColumn(columna);
			}
			libro.write(salida);
			return salida.toByteArray();
		} catch (IOException e) {
			throw new IllegalStateException("No se pudo generar el Excel del consolidado", e);
		}
	}

	private int titulo(Sheet hoja, int fila, String valor, CellStyle estilo) {
		Row row = hoja.createRow(fila);
		texto(row, 0, valor, estilo);
		return fila + 1;
	}

	private void texto(Row row, int columna, String valor, CellStyle estilo) {
		Cell cell = row.createCell(columna);
		cell.setCellValue(valor == null ? "" : valor);
		if (estilo != null) {
			cell.setCellStyle(estilo);
		}
	}

	private void numero(Row row, int columna, BigDecimal valor) {
		Cell cell = row.createCell(columna);
		if (valor != null) {
			cell.setCellValue(valor.doubleValue());
		}
	}

	private void numero(Row row, int columna, Integer valor) {
		Cell cell = row.createCell(columna);
		if (valor != null) {
			cell.setCellValue(valor.doubleValue());
		}
	}

	private CellStyle estilo(XSSFWorkbook libro, boolean negrita, int tamano) {
		CellStyle estilo = libro.createCellStyle();
		Font fuente = libro.createFont();
		fuente.setBold(negrita);
		fuente.setFontHeightInPoints((short) tamano);
		estilo.setFont(fuente);
		return estilo;
	}

	private CellStyle cabecera(XSSFWorkbook libro) {
		CellStyle estilo = estilo(libro, true, 11);
		estilo.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
		estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
		return estilo;
	}
}
