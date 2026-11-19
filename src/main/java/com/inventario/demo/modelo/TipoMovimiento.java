package com.inventario.demo.modelo;

import java.math.BigDecimal;

/**
 * Los seis tipos de movimiento de la sección 7.1. La cantidad siempre se guarda
 * en positivo: el tipo decide si suma o resta. Así el saldo se calcula y nunca
 * se escribe (RN01).
 */
public enum TipoMovimiento {

	INGRESO(1),
	ENTREGA(-1),
	DEVOLUCION(1),
	BAJA(-1),
	AJUSTE_MAS(1),
	AJUSTE_MENOS(-1);

	private final int signo;

	TipoMovimiento(int signo) {
		this.signo = signo;
	}

	public BigDecimal aplicadoA(BigDecimal cantidad) {
		return cantidad.multiply(BigDecimal.valueOf(signo));
	}
}
