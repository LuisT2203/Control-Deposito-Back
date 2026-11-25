package com.inventario.demo.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.inventario.demo.Dto.EntregaDTO;
import com.inventario.demo.interfacesService.IEntregaService;
import com.inventario.demo.modelo.TipoEntrega;
import com.inventario.demo.utils.MensajeResponse;

import jakarta.validation.Valid;

@Tag(name = "Entregas")
@RestController
@RequestMapping(value = "/api/entregas", produces = MediaType.APPLICATION_JSON_VALUE)
public class ControladorEntrega {

	private final IEntregaService entregaService;

	public ControladorEntrega(IEntregaService entregaService) {
		this.entregaService = entregaService;
	}

	/**
	 * Historial de entregas. Sin fechas toma el mes en curso, que es el uso real:
	 * «qué se le entregó a Consuelo este mes» (RF21).
	 */
	@GetMapping
	public ResponseEntity<MensajeResponse> listar(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
			@RequestParam(required = false) TipoEntrega tipo,
			@RequestParam(required = false) Integer idPersona,
			@RequestParam(required = false) Integer idArea,
			@RequestParam(required = false) Integer idProducto) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Entregas encontradas")
				.object(entregaService.listar(desde, hasta, tipo, idPersona, idArea, idProducto)).build());
	}

	/** Totales por producto con el mismo filtro, para no abrir entrega por entrega. */
	@GetMapping("/totales")
	public ResponseEntity<MensajeResponse> totales(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
			@RequestParam(required = false) TipoEntrega tipo,
			@RequestParam(required = false) Integer idPersona,
			@RequestParam(required = false) Integer idArea,
			@RequestParam(required = false) Integer idProducto) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Totales de entregas")
				.object(entregaService.totales(desde, hasta, tipo, idPersona, idArea, idProducto)).build());
	}

	@GetMapping("/{id}")
	public ResponseEntity<MensajeResponse> detalle(@PathVariable Integer id) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Entrega encontrada")
				.object(entregaService.detalle(id)).build());
	}

	/** Última entrega de ese producto a esa área, para el aviso de repetición. */
	@GetMapping("/ultima")
	public ResponseEntity<MensajeResponse> ultima(@RequestParam Integer idArea, @RequestParam Integer idProducto) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Última entrega")
				.object(entregaService.ultimaEntrega(idArea, idProducto)).build());
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> registrar(@Valid @RequestBody EntregaDTO dto) {
		return new ResponseEntity<>(MensajeResponse.builder().mensaje("Entrega registrada")
				.object(entregaService.registrar(dto)).build(), HttpStatus.CREATED);
	}
}
