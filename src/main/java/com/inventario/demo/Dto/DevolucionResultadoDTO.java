package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Getter;
import lombok.Setter;

/**
 * La devolución registrada. `idMovimientoBaja` viene con valor cuando la misma
 * acción devolvió y descartó el producto (D39).
 */
@Getter
@Setter
public class DevolucionResultadoDTO {

	private Integer idMovimiento;
	private Integer idMovimientoOrigen;
	private Integer idProducto;
	private String producto;
	private Integer idArea;
	private String area;
	private BigDecimal cantidad;
	private Integer idLote;
	private BigDecimal costoUnitario;
	private LocalDate fecha;
	private String usuario;
	private String observacion;
	private Integer idMovimientoBaja;
}
