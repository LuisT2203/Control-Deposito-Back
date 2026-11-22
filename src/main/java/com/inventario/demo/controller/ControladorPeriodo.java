package com.inventario.demo.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.inventario.demo.Dto.CierrePeriodoDTO;
import com.inventario.demo.interfacesService.IPeriodoService;
import com.inventario.demo.utils.MensajeResponse;

import jakarta.validation.Valid;

@Tag(name = "Períodos")
@RestController
@RequestMapping(value = "/api/periodos", produces = MediaType.APPLICATION_JSON_VALUE)
public class ControladorPeriodo {

	private final IPeriodoService periodoService;

	public ControladorPeriodo(IPeriodoService periodoService) {
		this.periodoService = periodoService;
	}

	@GetMapping
	public ResponseEntity<MensajeResponse> listar(@RequestParam(required = false) Integer idArea,
			@RequestParam(required = false) Integer idProducto) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Períodos encontrados")
				.object(periodoService.listar(idArea, idProducto)).build());
	}

	@PostMapping(value = "/{id}/cierre", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> cerrar(@PathVariable Integer id,
			@Valid @RequestBody CierrePeriodoDTO dto) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Período cerrado")
				.object(periodoService.cerrar(id, dto)).build());
	}
}
