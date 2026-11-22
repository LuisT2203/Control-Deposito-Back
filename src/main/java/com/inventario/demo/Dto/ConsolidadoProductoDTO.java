package com.inventario.demo.Dto;

import java.math.BigDecimal;

import com.inventario.demo.modelo.UnidadMedida;

import lombok.Getter;
import lombok.Setter;

/**
 * Una fila del consolidado por producto. `costo` es el de lo entregado con el
 * costo del lote (RN13); la devolución resta del neto pero no del gasto ya
 * hecho. `variacion` compara el neto con el mismo producto el mes anterior.
 */
@Getter
@Setter
public class ConsolidadoProductoDTO {

	private Integer idProducto;
	private String producto;
	private UnidadMedida unidad;
	private BigDecimal entregado;
	private BigDecimal devuelto;
	private BigDecimal neto;
	private BigDecimal costo;
	private BigDecimal netoMesAnterior;
	private BigDecimal variacion;
	/** Nulo cuando el mes anterior no tuvo consumo: no hay base de comparación. */
	private BigDecimal variacionPorcentaje;
}
