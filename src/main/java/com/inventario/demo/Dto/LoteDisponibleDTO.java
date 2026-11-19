package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Getter;
import lombok.Setter;

/**
 * Un lote con saldo, tal como lo consume la pantalla de entrega. Solo se
 * listan los lotes que tienen algo para entregar (RN02, RN23).
 */
@Getter
@Setter
public class LoteDisponibleDTO {

	private Integer idLote;
	private Integer idProducto;
	private String producto;
	private BigDecimal costoUnitario;
	private LocalDate fechaVencimiento;
	private BigDecimal saldo;
	private boolean vencido;
}
