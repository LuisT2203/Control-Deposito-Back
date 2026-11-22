package com.inventario.demo.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.inventario.demo.Dto.ConsolidadoDTO;
import com.inventario.demo.interfacesService.IConsolidadoService;
import com.inventario.demo.service.ConsolidadoExcelService;
import com.inventario.demo.utils.MensajeResponse;

@Tag(name = "Consolidado")
@RestController
@RequestMapping("/api/consolidado")
public class ControladorConsolidado {

	private static final MediaType XLSX = MediaType
			.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

	private final IConsolidadoService consolidadoService;
	private final ConsolidadoExcelService excelService;

	public ControladorConsolidado(IConsolidadoService consolidadoService,
			ConsolidadoExcelService excelService) {
		this.consolidadoService = consolidadoService;
		this.excelService = excelService;
	}

	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> consolidado(@RequestParam(required = false) String mes) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Consolidado del mes")
				.object(consolidadoService.consolidado(mes)).build());
	}

	@GetMapping(value = "/exportar", produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
	public ResponseEntity<byte[]> exportar(@RequestParam(required = false) String mes) {
		ConsolidadoDTO consolidado = consolidadoService.consolidado(mes);
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION,
						"attachment; filename=\"consolidado-" + consolidado.getMes() + ".xlsx\"")
				.contentType(XLSX)
				.body(excelService.generar(consolidado));
	}
}
