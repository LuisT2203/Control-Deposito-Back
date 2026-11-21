package com.inventario.demo.Dto;

import java.math.BigDecimal;

import com.inventario.demo.modelo.UnidadMedida;

import lombok.Getter;
import lombok.Setter;

/** Un producto activo que está en su mínimo o por debajo (RN07). */
@Getter
@Setter
public class StockBajoDTO {

	private Integer idProducto;
	private String nombre;
	private UnidadMedida unidad;
	private BigDecimal stock;
	private BigDecimal stockMinimo;
	/** Cuánto falta para llegar al mínimo; cero cuando está justo en el mínimo. */
	private BigDecimal faltante;
}
