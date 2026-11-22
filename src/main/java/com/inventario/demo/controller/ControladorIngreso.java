package com.inventario.demo.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.inventario.demo.Dto.IngresoDTO;
import com.inventario.demo.interfacesService.IIngresoService;
import com.inventario.demo.utils.MensajeResponse;

import jakarta.validation.Valid;

@Tag(name = "Ingresos")
@RestController
@RequestMapping(value = "/api/ingresos", produces = MediaType.APPLICATION_JSON_VALUE)
public class ControladorIngreso {

	private final IIngresoService ingresoService;

	public ControladorIngreso(IIngresoService ingresoService) {
		this.ingresoService = ingresoService;
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> registrar(@Valid @RequestBody IngresoDTO dto) {
		return new ResponseEntity<>(MensajeResponse.builder().mensaje("Ingreso registrado")
				.object(ingresoService.registrar(dto)).build(), HttpStatus.CREATED);
	}

	@GetMapping("/{id}")
	public ResponseEntity<MensajeResponse> detalle(@PathVariable Integer id) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Ingreso encontrado")
				.object(ingresoService.detalle(id)).build());
	}
}
