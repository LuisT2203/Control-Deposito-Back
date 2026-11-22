package com.inventario.demo.Dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

/** Vista previa del alta de productos por Excel (W2). */
@Getter
@Setter
public class ImportacionProductoDTO {

	private List<FilaProductoDTO> filas = new ArrayList<>();
	private int totalFilas;
	private int filasValidas;
	private int filasConError;
	private boolean puedeConfirmar;
	private String mensaje;
}
