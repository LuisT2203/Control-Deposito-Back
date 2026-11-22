package com.inventario.demo.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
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
import org.springframework.web.multipart.MultipartFile;

import com.inventario.demo.Dto.ProductoDTO;
import com.inventario.demo.interfacesService.IKardexService;
import com.inventario.demo.interfacesService.ILoteService;
import com.inventario.demo.interfacesService.IProductoImportacionService;
import com.inventario.demo.interfacesService.IProductoService;
import com.inventario.demo.utils.MensajeResponse;

import jakarta.validation.Valid;

@Tag(name = "Productos")
@RestController
@RequestMapping(value = "/api/productos", produces = MediaType.APPLICATION_JSON_VALUE)
public class ControladorProducto {

	private final IProductoService productoService;
	private final IKardexService kardexService;
	private final ILoteService loteService;
	private final IProductoImportacionService importacionService;

	public ControladorProducto(IProductoService productoService, IKardexService kardexService,
			ILoteService loteService, IProductoImportacionService importacionService) {
		this.productoService = productoService;
		this.kardexService = kardexService;
		this.loteService = loteService;
		this.importacionService = importacionService;
	}

	@GetMapping
	public ResponseEntity<MensajeResponse> listar(
			@RequestParam(defaultValue = "false") boolean incluirInactivos) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Productos encontrados")
				.object(productoService.listar(incluirInactivos)).build());
	}

	@GetMapping("/{id}")
	public ResponseEntity<MensajeResponse> listarId(@PathVariable Integer id) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Producto encontrado")
				.object(productoService.listarId(id)).build());
	}

	@GetMapping(value = "/plantilla", produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
	public ResponseEntity<byte[]> plantilla() {
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION,
						"attachment; filename=\"plantilla-alta-productos.xlsx\"")
				.contentType(MediaType.parseMediaType(
						"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
				.body(importacionService.plantilla());
	}

	@PostMapping(value = "/previsualizar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> previsualizar(@RequestParam("archivo") MultipartFile archivo) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Vista previa del alta de productos")
				.object(importacionService.previsualizar(archivo)).build());
	}

	@PostMapping(value = "/confirmar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> confirmar(@RequestParam("archivo") MultipartFile archivo) {
		return new ResponseEntity<>(MensajeResponse.builder().mensaje("Productos creados")
				.object(importacionService.confirmar(archivo)).build(), HttpStatus.CREATED);
	}

	@GetMapping("/{id}/kardex")
	public ResponseEntity<MensajeResponse> kardex(@PathVariable Integer id,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Kárdex del producto")
				.object(kardexService.kardex(id, desde, hasta)).build());
	}

	@GetMapping("/{id}/lotes")
	public ResponseEntity<MensajeResponse> lotes(@PathVariable Integer id,
			@RequestParam(defaultValue = "false") boolean incluirSinSaldo) {
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Lotes del producto")
				.object(loteService.lotesConSaldo(id, incluirSinSaldo)).build());
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> guardar(@Valid @RequestBody ProductoDTO dto) {
		return new ResponseEntity<>(MensajeResponse.builder().mensaje("Producto creado")
				.object(productoService.guardar(dto)).build(), HttpStatus.CREATED);
	}

	@PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MensajeResponse> actualizar(@PathVariable Integer id,
			@Valid @RequestBody ProductoDTO dto) {
		dto.setIdProducto(id);
		return ResponseEntity.ok(MensajeResponse.builder().mensaje("Producto actualizado")
				.object(productoService.actualizar(dto)).build());
	}

	@PutMapping("/{id}/activo")
	public ResponseEntity<MensajeResponse> cambiarActivo(@PathVariable Integer id,
			@RequestParam boolean activo) {
		return ResponseEntity.ok(MensajeResponse.builder()
				.mensaje(activo ? "Producto reactivado" : "Producto dado de baja")
				.object(productoService.cambiarActivo(id, activo)).build());
	}
}
