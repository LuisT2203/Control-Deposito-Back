package com.inventario.demo.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.inventario.demo.interfacesService.IInventarioInicialService;
import com.inventario.demo.utils.MensajeResponse;

@Tag(name = "Inventario inicial")
@RestController
@RequestMapping("/api/inventario-inicial")
public class ControladorInventarioInicial {

	private static final MediaType XLSX = MediaType
			.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

	private final IInventarioInicialService inventarioInicialService;

	public ControladorInventarioInicial(IInventarioInicialService inventarioInicialService) {
		this.inventarioInicialService = inventarioInicialService;
	}

	@GetMapping(value = "/plantilla", produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
	public ResponseEntity<byte[]> plantilla() {
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION,
						"attachment; filename=\"plantilla-inventario-inicial.xlsx\"")
				.contentType(XLSX)
				.body(inventarioInicialService.plantilla());
	}

	@PostMapping(value = "/previsualizar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> previsualizar(@RequestParam("archivo") MultipartFile archivo) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Vista previa del inventario inicial")
				.object(inventarioInicialService.previsualizar(archivo)).build());
	}

	@PostMapping(value = "/confirmar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> confirmar(@RequestParam("archivo") MultipartFile archivo,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Inventario inicial cargado")
				.object(inventarioInicialService.confirmar(archivo, fecha)).build());
	}
}
