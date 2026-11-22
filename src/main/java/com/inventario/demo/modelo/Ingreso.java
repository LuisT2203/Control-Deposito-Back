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
 * Cabecera de un ingreso al depósito. La fecha la pone el sistema (RN32) y el
 * usuario es siempre el ADMIN que lo registra (D36).
 */
@Entity
@Table(name = "ingreso")
@Getter
@Setter
@NoArgsConstructor
public class Ingreso {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_ingreso")
	private Integer idIngreso;

	@Column(nullable = false)
	private LocalDate fecha;

	@ManyToOne(optional = false)
	@JoinColumn(name = "id_usuario", nullable = false)
	private Usuario usuario;

	@Column(length = 255)
	private String observacion;

	/** Marca el ingreso de apertura: la base solo admite uno (RF11). */
	@Column(name = "es_inicial", nullable = false)
	private boolean esInicial;

	@Column(name = "creado_en", nullable = false)
	private LocalDateTime creadoEn;
}
