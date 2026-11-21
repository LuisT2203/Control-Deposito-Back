package com.inventario.demo.Dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Cierre administrativo de un período: solo ADMIN y con motivo (RN34, D27). */
@Getter
@Setter
public class CierrePeriodoDTO {

	@NotBlank(message = "El motivo del cierre es obligatorio")
	@Size(max = 255, message = "El motivo no puede superar los 255 caracteres")
	private String motivo;
}
