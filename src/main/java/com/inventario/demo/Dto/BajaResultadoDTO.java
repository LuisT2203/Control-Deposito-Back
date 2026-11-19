package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.inventario.demo.modelo.MotivoBaja;

import lombok.Getter;
import lombok.Setter;

/** La baja que quedó registrada, con el lote y el costo que descontó. */
@Getter
@Setter
public class BajaResultadoDTO {

	private Integer idMovimiento;
	private Integer idProducto;
	private String producto;
	private Integer idLote;
	private BigDecimal cantidad;
	private BigDecimal costoUnitario;
	private MotivoBaja motivo;
	private LocalDate fecha;
	private String usuario;
	private String observacion;
}
