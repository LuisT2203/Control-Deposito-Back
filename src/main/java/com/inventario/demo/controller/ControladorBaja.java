package com.inventario.demo.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.inventario.demo.Dto.BajaDTO;
import com.inventario.demo.interfacesService.IBajaService;
import com.inventario.demo.utils.MensajeResponse;

import jakarta.validation.Valid;

@Tag(name = "Bajas")
@RestController
@RequestMapping(value = "/api/bajas", produces = MediaType.APPLICATION_JSON_VALUE)
public class ControladorBaja {

	private final IBajaService bajaService;

	public ControladorBaja(IBajaService bajaService) {
		this.bajaService = bajaService;
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> registrar(@Valid @RequestBody BajaDTO dto) {
		return new ResponseEntity<>(MensajeResponse.builder().mensaje("Baja registrada")
				.object(bajaService.registrar(dto)).build(), HttpStatus.CREATED);
	}
}
