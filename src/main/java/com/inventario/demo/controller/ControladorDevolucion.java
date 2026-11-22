package com.inventario.demo.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.inventario.demo.Dto.DevolucionDTO;
import com.inventario.demo.interfacesService.IDevolucionService;
import com.inventario.demo.utils.MensajeResponse;

import jakarta.validation.Valid;

@Tag(name = "Devoluciones")
@RestController
@RequestMapping(value = "/api/devoluciones", produces = MediaType.APPLICATION_JSON_VALUE)
public class ControladorDevolucion {

	private final IDevolucionService devolucionService;

	public ControladorDevolucion(IDevolucionService devolucionService) {
		this.devolucionService = devolucionService;
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> registrar(@Valid @RequestBody DevolucionDTO dto) {
		return new ResponseEntity<>(MensajeResponse.builder().mensaje("Devolución registrada")
				.object(devolucionService.registrar(dto)).build(), HttpStatus.CREATED);
	}
}
