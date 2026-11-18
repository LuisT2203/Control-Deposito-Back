package com.inventario.demo.interfacesService;

import java.util.List;

import com.inventario.demo.Dto.ProductoDTO;

public interface IProductoService {

	List<ProductoDTO> listar(boolean incluirInactivos);

	ProductoDTO listarId(Integer id);

	ProductoDTO guardar(ProductoDTO dto);

	ProductoDTO actualizar(ProductoDTO dto);

	ProductoDTO cambiarActivo(Integer id, boolean activo);
}
