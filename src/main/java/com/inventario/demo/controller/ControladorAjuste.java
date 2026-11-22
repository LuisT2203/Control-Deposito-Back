package com.inventario.demo.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.inventario.demo.Dto.AjusteDTO;
import com.inventario.demo.interfacesService.IAjusteService;
import com.inventario.demo.utils.MensajeResponse;

import jakarta.validation.Valid;

@Tag(name = "Ajustes")
@RestController
@RequestMapping(value = "/api/ajustes", produces = MediaType.APPLICATION_JSON_VALUE)
public class ControladorAjuste {

	private final IAjusteService ajusteService;

	public ControladorAjuste(IAjusteService ajusteService) {
		this.ajusteService = ajusteService;
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> registrar(@Valid @RequestBody AjusteDTO dto) {
		return new ResponseEntity<>(MensajeResponse.builder().mensaje("Ajuste registrado")
				.object(ajusteService.registrar(dto)).build(), HttpStatus.CREATED);
	}
}
