package com.inventario.demo.modelo;

/**
 * Tipo de área del colegio. Se guarda como texto (VARCHAR) para que el DDL y
 * el esquema validado por Hibernate coincidan.
 */
public enum TipoArea {
	BANO,
	COCINA,
	ENFERMERIA,
	COSMETOLOGIA,
	OTRO
}
