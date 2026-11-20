package com.inventario.demo.modelo;

/**
 * Los dos circuitos de salida (D45). La de área lleva destino en cada línea y
 * abre período; la del personal no lleva destino, no toca períodos y se sigue
 * por persona y por mes. No se mezclan.
 */
public enum TipoEntrega {

	AREA,
	PERSONAL
}
