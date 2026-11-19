package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Getter;
import lombok.Setter;

/**
 * Un lote tal como lo devuelve el servidor, con el nombre del producto para que
 * la pantalla no tenga que cruzarlo.
 */
@Getter
@Setter
public class LoteDTO {

	private Integer idLote;
	private Integer idProducto;
	private String producto;
	private BigDecimal cantidad;
	private BigDecimal costoUnitario;
	private LocalDate fechaVencimiento;
}
