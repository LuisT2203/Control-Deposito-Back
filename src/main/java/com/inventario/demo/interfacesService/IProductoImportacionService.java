package com.inventario.demo.interfacesService;

import org.springframework.web.multipart.MultipartFile;

import com.inventario.demo.Dto.ImportacionProductoDTO;
import com.inventario.demo.Dto.ResultadoImportacionProductoDTO;

/** Alta de productos desde Excel: vista previa y confirmación (W2). */
public interface IProductoImportacionService {

	byte[] plantilla();

	ImportacionProductoDTO previsualizar(MultipartFile archivo);

	ResultadoImportacionProductoDTO confirmar(MultipartFile archivo);
}
