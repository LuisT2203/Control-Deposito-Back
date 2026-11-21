package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.inventario.demo.modelo.TipoMovimiento;

import lombok.Getter;
import lombok.Setter;

/** El ajuste que quedó registrado, con el saldo en que dejó al producto. */
@Getter
@Setter
public class AjusteResultadoDTO {

	private Integer idMovimiento;
	private Integer idProducto;
	private String producto;
	private Integer idLote;
	private BigDecimal cantidad;
	private BigDecimal costoUnitario;
	private TipoMovimiento tipo;
	private BigDecimal saldoDespues;
	private LocalDate fecha;
	private String usuario;
	private String observacion;
}
