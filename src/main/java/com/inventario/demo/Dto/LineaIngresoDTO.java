package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Una línea del ingreso: producto, cantidad, costo de factura y vencimiento.
 * Cada línea genera un lote (RN15).
 */
@Getter
@Setter
public class LineaIngresoDTO {

	@NotNull(message = "El producto es obligatorio")
	private Integer idProducto;

	@NotNull(message = "La cantidad es obligatoria")
	@DecimalMin(value = "0.01", message = "La cantidad debe ser mayor que cero")
	private BigDecimal cantidad;

	@NotNull(message = "El costo unitario es obligatorio")
	@DecimalMin(value = "0.01", message = "El costo unitario debe ser mayor que cero")
	private BigDecimal costoUnitario;

	private LocalDate fechaVencimiento;

	@Size(max = 255, message = "La observación no puede superar los 255 caracteres")
	private String observacion;
}
