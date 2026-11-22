package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.inventario.demo.modelo.UnidadMedida;

import lombok.Getter;
import lombok.Setter;

/** Una fila del Excel de alta de productos, ya validada contra el catálogo. */
@Getter
@Setter
public class FilaProductoDTO {

	private int numero;
	private String nombre;
	private UnidadMedida unidad;
	private BigDecimal stockMinimo;
	private boolean controlaVencimiento;
	private boolean unaPorArea;
	private boolean activo = true;

	private BigDecimal cantidad;
	private BigDecimal costoUnitario;
	private LocalDate fechaVencimiento;

	private List<String> errores = new ArrayList<>();
}
