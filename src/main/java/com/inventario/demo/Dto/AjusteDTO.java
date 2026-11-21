package com.inventario.demo.Dto;

import java.math.BigDecimal;

import com.inventario.demo.modelo.TipoMovimiento;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Corrección de un conteo (ECUS-07). No edita el movimiento original: agrega
 * uno nuevo que suma o resta, con observación obligatoria (RN01, RN31). Si el
 * producto tiene lotes, hay que indicar a cuál se aplica para que el saldo del
 * lote no se despegue del saldo del producto.
 */
@Getter
@Setter
public class AjusteDTO {

	@NotNull(message = "El producto es obligatorio")
	private Integer idProducto;

	private Integer idLote;

	/** Solo AJUSTE_MAS o AJUSTE_MENOS. */
	@NotNull(message = "Hay que indicar si el ajuste suma o resta")
	private TipoMovimiento tipo;

	@NotNull(message = "La cantidad es obligatoria")
	@DecimalMin(value = "0.01", message = "La cantidad debe ser mayor que cero")
	private BigDecimal cantidad;

	@NotBlank(message = "La observación es obligatoria")
	@Size(max = 255, message = "La observación no puede superar los 255 caracteres")
	private String observacion;
}
