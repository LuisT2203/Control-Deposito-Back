package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import com.inventario.demo.Dto.ConsolidadoAreaDTO;
import com.inventario.demo.Dto.ConsolidadoDTO;
import com.inventario.demo.Dto.ConsolidadoProductoDTO;
import com.inventario.demo.modelo.UnidadMedida;

class ConsolidadoExcelServiceTest {

	@Test
	void elExcelSeAbreYTieneLasDosTablas() throws IOException {
		ConsolidadoDTO consolidado = new ConsolidadoDTO();
		consolidado.setMes("2026-11");
		consolidado.setDesde(LocalDate.of(2026, 11, 1));
		consolidado.setHasta(LocalDate.of(2026, 11, 30));
		consolidado.setTotalEntregado(new BigDecimal("8"));
		consolidado.setTotalDevuelto(new BigDecimal("2"));
		consolidado.setTotalNeto(new BigDecimal("6"));
		consolidado.setTotalGasto(new BigDecimal("800"));
		consolidado.setTotalNetoMesAnterior(BigDecimal.ZERO);
		consolidado.setTotalGastoMesAnterior(BigDecimal.ZERO);
		consolidado.setEntregas(2);

		ConsolidadoProductoDTO producto = new ConsolidadoProductoDTO();
		producto.setIdProducto(1);
		producto.setProducto("Papel higiénico");
		producto.setUnidad(UnidadMedida.UND);
		producto.setEntregado(new BigDecimal("8"));
		producto.setDevuelto(new BigDecimal("2"));
		producto.setNeto(new BigDecimal("6"));
		producto.setCosto(new BigDecimal("800"));
		producto.setNetoMesAnterior(BigDecimal.ZERO);
		producto.setVariacion(new BigDecimal("6"));
		consolidado.setProductos(List.of(producto));

		ConsolidadoAreaDTO area = new ConsolidadoAreaDTO();
		area.setIdArea(1);
		area.setArea("Baño 1");
		area.setEntregado(new BigDecimal("8"));
		area.setDevuelto(new BigDecimal("2"));
		area.setCantidad(new BigDecimal("6"));
		area.setDiasPromedio(new BigDecimal("2.0"));
		area.setPeriodos(1);
		consolidado.setAreas(List.of(area));

		byte[] bytes = new ConsolidadoExcelService().generar(consolidado);

		assertTrue(bytes.length > 0);
		try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
			Sheet hoja = libro.getSheetAt(0);
			assertEquals("Consolidado 2026-11", hoja.getRow(0).getCell(0).getStringCellValue());
			assertTrue(contiene(hoja, "Papel higiénico"));
			assertTrue(contiene(hoja, "Baño 1"));
			assertTrue(contiene(hoja, "Por producto"));
			assertTrue(contiene(hoja, "Por área"));
		}
	}

	private boolean contiene(Sheet hoja, String texto) {
		for (Row fila : hoja) {
			for (Cell celda : fila) {
				if (celda.getCellType() == CellType.STRING && texto.equals(celda.getStringCellValue())) {
					return true;
				}
			}
		}
		return false;
	}
}
