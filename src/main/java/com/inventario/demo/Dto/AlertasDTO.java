package com.inventario.demo.Dto;

import java.util.List;

import lombok.Getter;
import lombok.Setter;

/** Los tres bloques del panel (ECUS-10). Nada se guarda: todo se calcula. */
@Getter
@Setter
public class AlertasDTO {

	private List<StockBajoDTO> stockBajo;
	private List<LoteAlertaDTO> porVencer;
	private List<LoteAlertaDTO> vencidos;
}
