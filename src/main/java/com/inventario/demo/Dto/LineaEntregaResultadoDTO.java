package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Getter;
import lombok.Setter;

/** Lo que quedó registrado por cada línea de una entrega. */
@Getter
@Setter
public class LineaEntregaResultadoDTO {

	private Integer idMovimiento;
	private Integer idProducto;
	private String producto;
	private Integer idArea;
	private String area;
	private BigDecimal cantidad;
	private Integer idLote;
	private BigDecimal costoUnitario;
	private LocalDate fechaVencimiento;
	/** Lo que ya volvió de esta línea; solo lo llena el detalle (D18). */
	private BigDecimal cantidadDevuelta;
	/** Lo que todavía se puede devolver: cantidad menos lo devuelto (RN25). */
	private BigDecimal cantidadDisponible;
}
