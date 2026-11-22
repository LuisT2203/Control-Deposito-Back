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

import com.inventario.demo.Dto.AreaDTO;
import com.inventario.demo.interfacesService.IAreaService;
import com.inventario.demo.utils.MensajeResponse;

import jakarta.validation.Valid;

@Tag(name = "Áreas")
@RestController
@RequestMapping(value = "/api/areas", produces = MediaType.APPLICATION_JSON_VALUE)
public class ControladorArea {

	private final IAreaService areaService;

	public ControladorArea(IAreaService areaService) {
		this.areaService = areaService;
	}

	@GetMapping
	public ResponseEntity<MensajeResponse> listar(
			@RequestParam(defaultValue = "false") boolean incluirInactivas) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Áreas encontradas")
				.object(areaService.listar(incluirInactivas)).build());
	}

	@GetMapping("/{id}")
	public ResponseEntity<MensajeResponse> listarId(@PathVariable Integer id) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Área encontrada")
				.object(areaService.listarId(id)).build());
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> guardar(@Valid @RequestBody AreaDTO dto) {
		return new ResponseEntity<>(MensajeResponse.builder().mensaje("Área creada")
				.object(areaService.guardar(dto)).build(), HttpStatus.CREATED);
	}

	@PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> actualizar(@PathVariable Integer id,
			@Valid @RequestBody AreaDTO dto) {
		dto.setIdArea(id);
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Área actualizada")
				.object(areaService.actualizar(dto)).build());
	}

	@PutMapping("/{id}/activo")
	public ResponseEntity<MensajeResponse> cambiarActivo(@PathVariable Integer id,
			@RequestParam boolean activo) {
		return ResponseEntity.ok(MensajeResponse.builder()
				.mensaje(activo ? "Área reactivada" : "Área desactivada")
				.object(areaService.cambiarActivo(id, activo)).build());
	}
}
