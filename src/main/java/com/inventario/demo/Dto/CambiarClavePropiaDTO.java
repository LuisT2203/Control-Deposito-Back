package com.inventario.demo.Dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Cambio de clave propio. Pide la actual para que quien tenga una sesión
 * abierta no pueda cambiarla sin conocerla, y la nueva se guarda cifrada.
 */
@Getter
@Setter
public class CambiarClavePropiaDTO {

	@NotBlank(message = "La clave actual es obligatoria")
	private String claveActual;

	@NotBlank(message = "La clave nueva es obligatoria")
	@Size(min = 10, max = 100, message = "La clave nueva debe tener entre 10 y 100 caracteres")
	private String claveNueva;
}
