package com.inventario.demo.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.inventario.demo.interfacesService.IAlertasService;
import com.inventario.demo.utils.MensajeResponse;

@Tag(name = "Alertas")
@RestController
@RequestMapping(value = "/api/alertas", produces = MediaType.APPLICATION_JSON_VALUE)
public class ControladorAlerta {

	private final IAlertasService alertasService;

	public ControladorAlerta(IAlertasService alertasService) {
		this.alertasService = alertasService;
	}

	@GetMapping
	public ResponseEntity<MensajeResponse> listar() {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Alertas del depósito")
				.object(alertasService.alertas()).build());
	}
}
