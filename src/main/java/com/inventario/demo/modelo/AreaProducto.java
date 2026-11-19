package com.inventario.demo.modelo;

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
 * Qué se controla en cada área. No lleva auditoría propia: se reemplaza
 * completo cada vez que se edita el área y la ficha del área guarda quién y
 * cuándo (RNF06).
 */
@Entity
@Table(name = "area_producto")
@Getter
@Setter
@NoArgsConstructor
public class AreaProducto {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_area_producto")
	private Integer idAreaProducto;

	@ManyToOne(optional = false)
	@JoinColumn(name = "id_area", nullable = false)
	private Area area;

	@ManyToOne(optional = false)
	@JoinColumn(name = "id_producto", nullable = false)
	private Producto producto;
}
