package com.inventario.demo.Dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.inventario.demo.modelo.TipoEntrega;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Cabecera de entrega: la persona que recibe, la observación y las líneas con
 * sus destinos. El área va en cada línea, así una sola entrega reparte a varios
 * baños (D42). El receptor es `idPersona`: una clave del catálogo y no un
 * nombre suelto (D43).
 */
@Getter
@Setter
public class EntregaDTO {

	private Integer idEntrega;
	private LocalDate fecha;
	private String usuario;

	@NotNull(message = "Elegí si la entrega es de área o al personal")
	private TipoEntrega tipo;

	@NotNull(message = "Elegí quién recibe la entrega")
	private Integer idPersona;

	/** Nombre de quien recibe, solo de lectura: lo completa el servidor. */
	private String receptor;

	@Size(max = 255, message = "La observación no puede superar los 255 caracteres")
	private String observacion;

	/**
	 * El cliente ya avisó que se repite una entrega de la misma área y producto
	 * dentro de las 24 horas y la persona confirmó igual.
	 */
	private boolean confirmarRepeticion;

	@NotEmpty(message = "La entrega necesita al menos una línea")
	@Valid
	private List<LineaEntregaDTO> lineas;

	private LocalDateTime creadoEn;

	/** Detalle de lo registrado: una fila por movimiento. */
	private List<LineaEntregaResultadoDTO> movimientos;
}
