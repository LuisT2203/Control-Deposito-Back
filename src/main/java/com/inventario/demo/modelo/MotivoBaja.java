package com.inventario.demo.modelo;

/**
 * Motivo de una baja. Solo aplica a los movimientos de tipo BAJA.
 */
public enum MotivoBaja {

	VENCIMIENTO,
	DANO,
	/**
	 * Se terminó el envase del producto y se descuenta de a una unidad (RN18).
	 * Antes se llamaba COSTAL_TERMINADO y estaba atado al detergente.
	 */
	PRODUCTO_TERMINADO,
	OTRO
}
