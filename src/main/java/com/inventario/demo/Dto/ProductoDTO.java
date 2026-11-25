package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.inventario.demo.modelo.UnidadMedida;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductoDTO {

	private Integer idProducto;

	@NotBlank(message = "El nombre es obligatorio")
	@Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
	private String nombre;

	@NotNull(message = "La unidad es obligatoria")
	private UnidadMedida unidad;

	@NotNull(message = "El stock mínimo es obligatorio")
	@DecimalMin(value = "0", message = "El stock mínimo no puede ser negativo")
	private BigDecimal stockMinimo;

	private boolean controlaVencimiento;

	/** A un área se entrega una unidad por vez de este producto (RN10). */
	private boolean unaPorArea;

	/** Al terminar el envase se descuenta una unidad (RN18). */
	private boolean descuentaAlTerminar;

	private boolean activo = true;

	/** Saldo calculado, de solo lectura: nunca se guarda (RN01). */
	private BigDecimal stock;

	/** Lotes con saldo, del que vence primero al último (RN23). */
	private java.util.List<LoteResumenDTO> lotes;

	private LocalDateTime actualizadoEn;

	private String actualizadoPor;
}
