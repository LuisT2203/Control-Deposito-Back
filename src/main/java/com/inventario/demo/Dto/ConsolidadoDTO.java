package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

/**
 * Consolidado de un mes (ECUS-13). Todo sale de los movimientos: entregado,
 * devuelto, neto y costo por producto, y cantidad y días promedio por área.
 * El mes anterior viene para comparar, no se guarda.
 */
@Getter
@Setter
public class ConsolidadoDTO {

	private String mes;
	private LocalDate desde;
	private LocalDate hasta;
	private BigDecimal totalEntregado;
	private BigDecimal totalDevuelto;
	private BigDecimal totalNeto;
	private BigDecimal totalGasto;
	private BigDecimal totalNetoMesAnterior;
	private BigDecimal totalGastoMesAnterior;
	private Integer entregas;
	private List<ConsolidadoProductoDTO> productos;
	private List<ConsolidadoAreaDTO> areas;
}
