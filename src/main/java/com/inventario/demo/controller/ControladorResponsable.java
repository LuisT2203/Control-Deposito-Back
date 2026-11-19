package com.inventario.demo.controller;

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

import com.inventario.demo.Dto.ResponsableDTO;
import com.inventario.demo.interfacesService.IResponsableService;
import com.inventario.demo.utils.MensajeResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping(value = "/api/responsables", produces = MediaType.APPLICATION_JSON_VALUE)
public class ControladorResponsable {

	private final IResponsableService responsableService;

	public ControladorResponsable(IResponsableService responsableService) {
		this.responsableService = responsableService;
	}

	@GetMapping
	public ResponseEntity<MensajeResponse> listar(
			@RequestParam(defaultValue = "false") boolean incluirInactivos) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Responsables encontrados")
				.object(responsableService.listar(incluirInactivos)).build());
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> guardar(@Valid @RequestBody ResponsableDTO dto) {
		return new ResponseEntity<>(MensajeResponse.builder().mensaje("Responsable creado")
				.object(responsableService.guardar(dto)).build(), HttpStatus.CREATED);
	}

	@PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> actualizar(@PathVariable Integer id,
			@Valid @RequestBody ResponsableDTO dto) {
		dto.setIdResponsable(id);
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Responsable actualizado")
				.object(responsableService.actualizar(dto)).build());
	}

	@PutMapping("/{id}/activo")
	public ResponseEntity<MensajeResponse> cambiarActivo(@PathVariable Integer id,
			@RequestParam boolean activo) {
		return ResponseEntity.ok(MensajeResponse.builder()
				.mensaje(activo ? "Responsable reactivado" : "Responsable desactivado")
				.object(responsableService.cambiarActivo(id, activo)).build());
	}
}
