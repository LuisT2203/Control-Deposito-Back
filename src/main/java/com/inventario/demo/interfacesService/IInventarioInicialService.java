package com.inventario.demo.interfacesService;

import java.time.LocalDate;

import org.springframework.web.multipart.MultipartFile;

import com.inventario.demo.Dto.ImportacionInventarioDTO;
import com.inventario.demo.Dto.IngresoDTO;

public interface IInventarioInicialService {

	/** Plantilla Excel con los productos activos (RF11). */
	byte[] plantilla();

	/** Lee el archivo y devuelve la vista previa sin escribir nada (ECUS-08). */
	ImportacionInventarioDTO previsualizar(MultipartFile archivo);

	/** Crea el ingreso de apertura con sus lotes (RF11, RN32). */
	IngresoDTO confirmar(MultipartFile archivo, LocalDate fecha);
}
