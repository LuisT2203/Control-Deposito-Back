package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Getter;
import lombok.Setter;

/** Un lote con saldo, para mostrarlo en el listado de productos. */
@Getter
@Setter
public class LoteResumenDTO {

	private Integer idLote;
	private BigDecimal cantidad;
	private LocalDate fechaVencimiento;
}
