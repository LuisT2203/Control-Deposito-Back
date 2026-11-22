package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Getter;
import lombok.Setter;

/** Resultado de confirmar el alta de productos por Excel. */
@Getter
@Setter
public class ResultadoImportacionProductoDTO {

	private Integer idIngreso;
	private LocalDate fecha;
	private int productos;
	private BigDecimal unidades;
	private BigDecimal costoTotal;
}
