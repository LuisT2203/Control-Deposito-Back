package com.inventario.demo.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.inventario.demo.interfacesService.IMovimientoService;
import com.inventario.demo.utils.MensajeResponse;

@Tag(name = "Movimientos y kárdex")
@RestController
@RequestMapping(value = "/api/movimientos", produces = MediaType.APPLICATION_JSON_VALUE)
public class ControladorMovimiento {

	private final IMovimientoService movimientoService;

	public ControladorMovimiento(IMovimientoService movimientoService) {
		this.movimientoService = movimientoService;
	}

	@GetMapping
	public ResponseEntity<MensajeResponse> ultimos(@RequestParam(defaultValue = "5") int limite) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Últimos movimientos")
				.object(movimientoService.ultimos(limite)).build());
	}
}
