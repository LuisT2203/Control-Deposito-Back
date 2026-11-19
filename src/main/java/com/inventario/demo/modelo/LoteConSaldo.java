package com.inventario.demo.modelo;

import java.math.BigDecimal;

/**
 * Un lote con su saldo actual. Es la vista que usan la entrega y la pantalla
 * para elegir de dónde sale el producto: el lote es la unidad de costo (D07).
 */
public record LoteConSaldo(Lote lote, BigDecimal saldo) {
}
