package com.inventario.demo.modelo;

import java.math.BigDecimal;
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

@Entity
@Table(name = "producto")
@Getter
@Setter
@NoArgsConstructor
public class Producto {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_producto")
	private Integer idProducto;

	@Column(nullable = false, unique = true, length = 100)
	private String nombre;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, length = 20)
	private UnidadMedida unidad;

	@Column(name = "stock_minimo", nullable = false, precision = 12, scale = 2)
	private BigDecimal stockMinimo = BigDecimal.ZERO;

	@Column(name = "controla_vencimiento", nullable = false)
	private boolean controlaVencimiento;

	/** Se entrega de a una unidad por área (RN10, D41). */
	@Column(name = "una_por_area", nullable = false)
	private boolean unaPorArea;

	/**
	 * Al terminar el envase se descuenta una unidad con el motivo producto
	 * terminado (RN18). Sirve para cualquier producto que se consuma por envase.
	 */
	@Column(name = "descuenta_al_terminar", nullable = false)
	private boolean descuentaAlTerminar;

	@Column(nullable = false)
	private boolean activo = true;

	@Column(name = "actualizado_en")
	private LocalDateTime actualizadoEn;

	@ManyToOne
	@JoinColumn(name = "actualizado_por")
	private Usuario actualizadoPor;
}
