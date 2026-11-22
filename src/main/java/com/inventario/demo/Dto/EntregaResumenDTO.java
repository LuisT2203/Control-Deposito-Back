package com.inventario.demo.Dto;

import java.time.LocalDate;

import com.inventario.demo.modelo.TipoEntrega;

import lombok.Getter;
import lombok.Setter;

/**
 * Una fila del historial de entregas. No lleva las líneas: la lista sería
 * pesada y la pantalla las pide al abrir el detalle. Sí lleva cuántas líneas y
 * cuántos destinos tiene, que es lo que se lee de un vistazo.
 */
@Getter
@Setter
public class EntregaResumenDTO {

	private Integer idEntrega;
	private TipoEntrega tipo;
	private LocalDate fecha;
	private Integer idPersona;
	private String receptor;
	private String usuario;
	private String observacion;
	private long cantidadLineas;
	private long cantidadDestinos;
	/** Costo de las líneas de la entrega, para leerlo sin abrir el detalle. */
	private java.math.BigDecimal total;
}
