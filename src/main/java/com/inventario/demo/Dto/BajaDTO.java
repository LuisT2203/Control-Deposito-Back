package com.inventario.demo.Dto;

import java.math.BigDecimal;

import com.inventario.demo.modelo.MotivoBaja;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Una baja descuenta stock con un motivo. Si no se indica lote, el servidor
 * toma el que vence primero con saldo suficiente, igual que en la entrega.
 */
@Getter
@Setter
public class BajaDTO {

	@NotNull(message = "El producto es obligatorio")
	private Integer idProducto;

	private Integer idLote;

	@NotNull(message = "La cantidad es obligatoria")
	@DecimalMin(value = "0.01", message = "La cantidad debe ser mayor que cero")
	private BigDecimal cantidad;

	@NotNull(message = "El motivo de la baja es obligatorio")
	private MotivoBaja motivo;

	@Size(max = 255, message = "La observación no puede superar los 255 caracteres")
	private String observacion;
}
