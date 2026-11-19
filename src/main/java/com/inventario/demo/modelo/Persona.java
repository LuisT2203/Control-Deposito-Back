package com.inventario.demo.modelo;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Integrante del personal del colegio. Es una sola entidad para todos: tener un
 * área a cargo es una relación que vive en {@link Area}, no un tipo de persona
 * (D44). Por eso alguien puede no tener ninguna área y aun así recibir
 * entregas.
 */
@Entity
@Table(name = "persona")
@Getter
@Setter
@NoArgsConstructor
public class Persona {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_persona")
	private Integer idPersona;

	@Column(nullable = false, unique = true, length = 80)
	private String nombre;

	@Column(nullable = false)
	private boolean activo = true;

	@Column(name = "actualizado_en")
	private LocalDateTime actualizadoEn;

	@ManyToOne
	@JoinColumn(name = "actualizado_por")
	private Usuario actualizadoPor;
}
