package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.inventario.demo.modelo.UnidadMedida;

import lombok.Getter;
import lombok.Setter;

/**
 * Un lote con saldo y su vencimiento. `dias` es la distancia a hoy: positiva
 * mientras falta, cero si vence hoy y negativa si ya venció (RN16, RN17).
 */
@Getter
@Setter
public class LoteAlertaDTO {

	private Integer idProducto;
	private String producto;
	private UnidadMedida unidad;
	private Integer idLote;
	private BigDecimal saldo;
	private LocalDate fechaVencimiento;
	private long dias;
}
