package com.inventario.demo.Dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

/**
 * Vista previa del inventario inicial: las filas leídas, las que tienen error y
 * si se puede confirmar. `hayInventarioInicial` avisa que ya se cargó una vez
 * (RF11, ECUS-08).
 */
@Getter
@Setter
public class ImportacionInventarioDTO {

	private List<FilaInventarioDTO> filas = new ArrayList<>();
	private int totalFilas;
	private int filasValidas;
	private int filasConError;
	private boolean hayInventarioInicial;
	private boolean puedeConfirmar;
	private String mensaje;
}
