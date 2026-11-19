package com.inventario.demo.Dto;

import java.time.LocalDateTime;
import java.util.List;

import com.inventario.demo.modelo.TipoArea;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AreaDTO {

	private Integer idArea;

	@NotBlank(message = "El nombre del área es obligatorio")
	@Size(max = 80, message = "El nombre del área no puede superar los 80 caracteres")
	private String nombre;

	@NotNull(message = "El tipo de área es obligatorio")
	private TipoArea tipo;

	@Size(max = 10, message = "El número del área no puede superar los 10 caracteres")
	private String numero;

	@NotNull(message = "La persona a cargo es obligatoria")
	private Integer idPersona;

	/** Nombre de la persona a cargo, solo de lectura: lo completa el servidor. */
	private String persona;

	private boolean activo = true;

	/**
	 * Productos habilitados en el área. Es la entrada del alta y de la edición.
	 * Si no viene en el cuerpo, la edición conserva lo que ya estaba; una lista
	 * vacía quita todas las habilitaciones.
	 */
	private List<Integer> idsProductos;

	private LocalDateTime actualizadoEn;

	private String actualizadoPor;
}
