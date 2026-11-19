package com.inventario.demo.Dto;

import java.math.BigDecimal;

import com.inventario.demo.modelo.UnidadMedida;

import lombok.Getter;
import lombok.Setter;

/**
 * Cuánto se entregó de un producto para el filtro elegido (ECUS-17). Sirve para
 * responder «este mes a Consuelo se le dieron 24 papeles higiénicos» sin abrir
 * cada entrega una por una.
 */
@Getter
@Setter
public class TotalEntregaDTO {

	private Integer idProducto;
	private String producto;
	private UnidadMedida unidad;
	private BigDecimal cantidad;
	private BigDecimal costo;
}
