package com.inventario.demo.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.inventario.demo.Dto.PersonaDTO;
import com.inventario.demo.interfacesService.IPersonaService;
import com.inventario.demo.utils.MensajeResponse;

import jakarta.validation.Valid;

@Tag(name = "Personal")
@RestController
@RequestMapping(value = "/api/personas", produces = MediaType.APPLICATION_JSON_VALUE)
public class ControladorPersona {

	private final IPersonaService personaService;

	public ControladorPersona(IPersonaService personaService) {
		this.personaService = personaService;
	}

	@GetMapping
	public ResponseEntity<MensajeResponse> listar(
			@RequestParam(defaultValue = "false") boolean incluirInactivos) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Personal encontrado")
				.object(personaService.listar(incluirInactivos)).build());
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> guardar(@Valid @RequestBody PersonaDTO dto) {
		return new ResponseEntity<>(MensajeResponse.builder().mensaje("Persona creada")
				.object(personaService.guardar(dto)).build(), HttpStatus.CREATED);
	}

	@PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> actualizar(@PathVariable Integer id,
			@Valid @RequestBody PersonaDTO dto) {
		dto.setIdPersona(id);
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Persona actualizada")
				.object(personaService.actualizar(dto)).build());
	}

	@PutMapping("/{id}/activo")
	public ResponseEntity<MensajeResponse> cambiarActivo(@PathVariable Integer id,
			@RequestParam boolean activo) {
		return ResponseEntity.ok(MensajeResponse.builder()
				.mensaje(activo ? "Persona reactivada" : "Persona desactivada")
				.object(personaService.cambiarActivo(id, activo)).build());
	}
}
