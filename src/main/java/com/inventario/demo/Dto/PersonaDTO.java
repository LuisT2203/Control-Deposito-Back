package com.inventario.demo.Dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Una persona del personal, con área a cargo o sin ella (D44). */
@Getter
@Setter
public class PersonaDTO {

	private Integer idPersona;

	@NotBlank(message = "El nombre es obligatorio")
	@Size(max = 80, message = "El nombre no puede superar los 80 caracteres")
	private String nombre;

	private boolean activo = true;

	private LocalDateTime actualizadoEn;

	private String actualizadoPor;
}
