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

@Entity
@Table(name = "responsable")
@Getter
@Setter
@NoArgsConstructor
public class Responsable {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_responsable")
	private Integer idResponsable;

	@Column(nullable = false, length = 80)
	private String nombre;

	@Column(nullable = false)
	private boolean activo = true;

	@Column(name = "actualizado_en")
	private LocalDateTime actualizadoEn;

	@ManyToOne
	@JoinColumn(name = "actualizado_por")
	private Usuario actualizadoPor;
}
