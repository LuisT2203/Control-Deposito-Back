package com.inventario.demo.Dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponsableDTO {

	private Integer idResponsable;

	@NotBlank(message = "El nombre del responsable es obligatorio")
	@Size(max = 80, message = "El nombre del responsable no puede superar los 80 caracteres")
	private String nombre;

	private boolean activo = true;

	private LocalDateTime actualizadoEn;

	private String actualizadoPor;
}
