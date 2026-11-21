package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.inventario.demo.modelo.UnidadMedida;

import lombok.Getter;
import lombok.Setter;

/**
 * Un período de un par área y producto con lo que se entregó y devolvió dentro
 * de él. Los días son calendario (D22): del 9 al 11 son 2 días. El período
 * abierto no tiene fin ni días: la pantalla lo marca «en curso» (RN09, RN27).
 */
@Getter
@Setter
public class PeriodoDTO {

	private Integer idPeriodo;
	private Integer idArea;
	private String area;
	private Integer idProducto;
	private String producto;
	private UnidadMedida unidad;
	private LocalDate fechaInicio;
	private LocalDate fechaFin;
	private Long dias;
	private boolean abierto;
	private String motivoCierre;
	private String usuarioCierre;
	private BigDecimal cantidadEntregada;
	private BigDecimal cantidadDevuelta;
	private Integer entregas;
}
