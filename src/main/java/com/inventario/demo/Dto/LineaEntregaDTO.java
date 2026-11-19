package com.inventario.demo.Dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Una línea de entrega: producto, cantidad y destino. `idArea` nulo significa
 * que esa línea es para la persona que recibe (RN04). `idLote` es opcional: si
 * no viene, el servidor elige el lote que vence primero con saldo suficiente
 * (RN23).
 */
@Getter
@Setter
public class LineaEntregaDTO {

	@NotNull(message = "El producto es obligatorio")
	private Integer idProducto;

	private Integer idLote;

	private Integer idArea;

	@NotNull(message = "La cantidad es obligatoria")
	@DecimalMin(value = "0.01", message = "La cantidad debe ser mayor que cero")
	private BigDecimal cantidad;

	@Size(max = 255, message = "La observación no puede superar los 255 caracteres")
	private String observacion;
}
