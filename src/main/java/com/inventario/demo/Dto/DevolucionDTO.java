package com.inventario.demo.Dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Devolución de una línea de entrega. Apunta al movimiento de origen, no a la
 * cabecera: el tope se controla línea por línea y el stock vuelve a ese lote
 * (D18, D35). La observación es obligatoria (RN25) y «descartar» registra la
 * devolución y la baja de daño en la misma transacción (D39).
 */
@Getter
@Setter
public class DevolucionDTO {

	@NotNull(message = "La línea de entrega es obligatoria")
	private Integer idMovimientoOrigen;

	@NotNull(message = "La cantidad es obligatoria")
	@DecimalMin(value = "0.01", message = "La cantidad debe ser mayor que cero")
	private BigDecimal cantidad;

	@NotBlank(message = "La devolución necesita una observación")
	@Size(max = 255, message = "La observación no puede superar los 255 caracteres")
	private String observacion;

	/** El producto está roto: devolver y descartar en una sola acción (D39). */
	private boolean descartar;
}
