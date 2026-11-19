package com.inventario.demo.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.inventario.demo.Dto.EntregaDTO;
import com.inventario.demo.interfacesService.IEntregaService;
import com.inventario.demo.utils.MensajeResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping(value = "/api/entregas", produces = MediaType.APPLICATION_JSON_VALUE)
public class ControladorEntrega {

	private final IEntregaService entregaService;

	public ControladorEntrega(IEntregaService entregaService) {
		this.entregaService = entregaService;
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> registrar(@Valid @RequestBody EntregaDTO dto) {
		return new ResponseEntity<>(MensajeResponse.builder().mensaje("Entrega registrada")
				.object(entregaService.registrar(dto)).build(), HttpStatus.CREATED);
	}
}
