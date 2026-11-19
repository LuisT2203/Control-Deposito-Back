package com.inventario.demo.Dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Cabecera de entrega: receptor, observación y las líneas con sus destinos.
 * El área va en cada línea, así una sola entrega reparte a varios baños (D42).
 */
@Getter
@Setter
public class EntregaDTO {

	private Integer idEntrega;
	private LocalDate fecha;
	private String usuario;

	@NotBlank(message = "El receptor es obligatorio")
	@Size(max = 80, message = "El receptor no puede superar los 80 caracteres")
	private String receptor;

	@Size(max = 255, message = "La observación no puede superar los 255 caracteres")
	private String observacion;

	@NotEmpty(message = "La entrega necesita al menos una línea")
	@Valid
	private List<LineaEntregaDTO> lineas;

	private LocalDateTime creadoEn;

	/** Detalle de lo registrado: una fila por movimiento. */
	private List<LineaEntregaResultadoDTO> movimientos;
}
