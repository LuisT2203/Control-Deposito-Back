package com.inventario.demo.modelo;

import java.time.LocalDate;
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
 * Cabecera de una salida del depósito. El destino no está acá: cada movimiento
 * de la entrega lleva su área, así una sola entrega puede repartir seis papeles
 * en seis baños (D42). Quien recibe es una persona del catálogo, no un texto
 * libre (RN03, D43), y esa clave es la que permite ver todas sus entregas.
 */
@Entity
@Table(name = "entrega")
@Getter
@Setter
@NoArgsConstructor
public class Entrega {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_entrega")
	private Integer idEntrega;

	@Column(nullable = false)
	private LocalDate fecha;

	@ManyToOne(optional = false)
	@JoinColumn(name = "id_persona", nullable = false)
	private Persona persona;

	@ManyToOne(optional = false)
	@JoinColumn(name = "id_usuario", nullable = false)
	private Usuario usuario;

	@Column(length = 255)
	private String observacion;

	@Column(name = "creado_en", nullable = false)
	private LocalDateTime creadoEn;
}
