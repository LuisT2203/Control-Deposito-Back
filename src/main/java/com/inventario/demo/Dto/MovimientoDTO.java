package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.inventario.demo.modelo.MotivoBaja;
import com.inventario.demo.modelo.TipoMovimiento;

import lombok.Getter;
import lombok.Setter;

/**
 * Una fila del kárdex. `cantidad` es siempre positiva y `efecto` trae el signo
 * ya aplicado, para que la pantalla no repita la tabla de signos. Los saldos
 * los calcula el servidor (RN12).
 */
@Getter
@Setter
public class MovimientoDTO {

	private Integer idMovimiento;
	private LocalDate fecha;
	private TipoMovimiento tipo;
	private MotivoBaja motivo;
	private BigDecimal cantidad;
	private BigDecimal efecto;
	private BigDecimal saldoAntes;
	private BigDecimal saldoDespues;
	private BigDecimal costoUnitario;
	private Integer idLote;
	private LocalDate fechaVencimiento;
	private Integer idProducto;
	private String producto;
	private com.inventario.demo.modelo.UnidadMedida unidad;
	private Integer idArea;
	private String area;
	/** Documento que originó el movimiento: la entrega o el ingreso. */
	private Integer idEntrega;
	private Integer idIngreso;
	private String usuario;
	private String observacion;
}
