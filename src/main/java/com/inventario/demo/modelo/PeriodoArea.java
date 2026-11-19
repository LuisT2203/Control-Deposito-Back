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
 * Período de un par área y producto: desde la entrega que lo abre hasta la
 * entrega siguiente (D30). `fecha_fin` nulo es el período abierto; la base
 * garantiza uno solo con la columna generada `abierto` (D26), que no se mapea
 * porque la calcula MySQL.
 */
@Entity
@Table(name = "periodo_area")
@Getter
@Setter
@NoArgsConstructor
public class PeriodoArea {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_periodo")
	private Integer idPeriodo;

	@ManyToOne(optional = false)
	@JoinColumn(name = "id_area", nullable = false)
	private Area area;

	@ManyToOne(optional = false)
	@JoinColumn(name = "id_producto", nullable = false)
	private Producto producto;

	@Column(name = "fecha_inicio", nullable = false)
	private LocalDate fechaInicio;

	@Column(name = "fecha_fin")
	private LocalDate fechaFin;

	/** Solo lo completa el cierre administrativo (RN34). */
	@Column(name = "motivo_cierre", length = 255)
	private String motivoCierre;

	/** Solo lo completa el cierre administrativo (RN34). */
	@ManyToOne
	@JoinColumn(name = "id_usuario_cierre")
	private Usuario usuarioCierre;

	@Column(name = "actualizado_en")
	private LocalDateTime actualizadoEn;

	@ManyToOne
	@JoinColumn(name = "actualizado_por")
	private Usuario actualizadoPor;
}
