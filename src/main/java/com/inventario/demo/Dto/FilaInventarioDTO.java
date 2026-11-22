package com.inventario.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

/** Una fila de la vista previa del inventario inicial (ECUS-08). */
@Getter
@Setter
public class FilaInventarioDTO {

	private Integer numero;
	private String producto;
	private Integer idProducto;
	private String unidad;
	private BigDecimal cantidad;
	private BigDecimal costoUnitario;
	private LocalDate fechaVencimiento;
	private List<String> errores = new ArrayList<>();
}
