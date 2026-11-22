package com.inventario.demo.Dto;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

/**
 * Una fila del consolidado por área. `cantidad` es el neto (entregado menos
 * devuelto) y `diasPromedio` promedia los períodos cerrados que empezaron en
 * el mes (D48); un área sin períodos cerrados no tiene promedio.
 */
@Getter
@Setter
public class ConsolidadoAreaDTO {

	private Integer idArea;
	private String area;
	private BigDecimal entregado;
	private BigDecimal devuelto;
	private BigDecimal cantidad;
	private BigDecimal diasPromedio;
	private Integer periodos;
}
