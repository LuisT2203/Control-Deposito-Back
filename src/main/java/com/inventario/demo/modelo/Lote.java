package com.inventario.demo.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;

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
 * Lote: la unidad de costo (D07). Todo ingreso crea uno por línea (RN15), y el
 * costo de cualquier salida es el del lote elegido (RN13).
 */
@Entity
@Table(name = "lote")
@Getter
@Setter
@NoArgsConstructor
public class Lote {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_lote")
	private Integer idLote;

	@ManyToOne(optional = false)
	@JoinColumn(name = "id_producto", nullable = false)
	private Producto producto;

	@ManyToOne(optional = false)
	@JoinColumn(name = "id_ingreso", nullable = false)
	private Ingreso ingreso;

	@Column(name = "costo_unitario", nullable = false, precision = 12, scale = 2)
	private BigDecimal costoUnitario;

	@Column(name = "fecha_vencimiento")
	private LocalDate fechaVencimiento;

	@Column(name = "cantidad_inicial", nullable = false, precision = 12, scale = 2)
	private BigDecimal cantidadInicial;
}
