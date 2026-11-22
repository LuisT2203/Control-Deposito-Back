package com.inventario.demo.Dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Ingreso al depósito. En la entrada solo viajan la observación y las líneas:
 * la fecha y el usuario los pone el servidor (RN32, D36). En la salida se
 * agregan los lotes creados.
 */
@Getter
@Setter
public class IngresoDTO {

	private Integer idIngreso;

	private LocalDate fecha;

	private String usuario;

	@Size(max = 255, message = "La observación no puede superar los 255 caracteres")
	private String observacion;

	/** Verdadero solo en el ingreso de apertura (RF11). */
	private boolean esInicial;

	@NotEmpty(message = "El ingreso necesita al menos una línea")
	@Valid
	private List<LineaIngresoDTO> lineas;

	private List<LoteDTO> lotes;

	private LocalDateTime creadoEn;
}
