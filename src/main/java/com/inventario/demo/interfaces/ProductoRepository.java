package com.inventario.demo.interfaces;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.inventario.demo.modelo.Producto;

public interface ProductoRepository extends JpaRepository<Producto, Integer> {

	List<Producto> findByActivoTrueOrderByNombreAsc();

	List<Producto> findAllByOrderByNombreAsc();

	Optional<Producto> findByNombreIgnoreCase(String nombre);

	boolean existsByNombreIgnoreCase(String nombre);

	boolean existsByNombreIgnoreCaseAndIdProductoNot(String nombre, Integer idProducto);
}
