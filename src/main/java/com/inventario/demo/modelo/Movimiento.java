package com.inventario.demo.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Un movimiento del kárdex. Nunca se edita ni se borra: corregir es un ajuste
 * con observación (RN01, D15). Una devolución apunta con `movimientoOrigen` al
 * movimiento de entrega del que salió, y así se controla el tope acumulado
 * (D18).
 */
@Entity
@Table(name = "movimiento")
@Getter
@Setter
@NoArgsConstructor
public class Movimiento {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_movimiento")
	private Integer idMovimiento;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, length = 20)
	private TipoMovimiento tipo;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(length = 20)
	private MotivoBaja motivo;

	@Column(nullable = false)
	private LocalDate fecha;

	@ManyToOne(optional = false)
	@JoinColumn(name = "id_producto", nullable = false)
	private Producto producto;

	@ManyToOne
	@JoinColumn(name = "id_lote")
	private Lote lote;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal cantidad;

	@Column(name = "costo_unitario", precision = 12, scale = 2)
	private BigDecimal costoUnitario;

	@ManyToOne
	@JoinColumn(name = "id_entrega")
	private Entrega entrega;

	@ManyToOne
	@JoinColumn(name = "id_area")
	private Area area;

	@ManyToOne
	@JoinColumn(name = "id_movimiento_origen")
	private Movimiento movimientoOrigen;

	@ManyToOne(optional = false)
	@JoinColumn(name = "id_usuario", nullable = false)
	private Usuario usuario;

	@Column(length = 255)
	private String observacion;

	@Column(name = "creado_en", nullable = false)
	private LocalDateTime creadoEn;
}
