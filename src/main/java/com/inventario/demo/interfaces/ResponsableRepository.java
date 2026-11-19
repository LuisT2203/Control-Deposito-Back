package com.inventario.demo.interfaces;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.inventario.demo.modelo.Responsable;

public interface ResponsableRepository extends JpaRepository<Responsable, Integer> {

	List<Responsable> findByActivoTrueOrderByNombreAsc();

	List<Responsable> findAllByOrderByNombreAsc();

	Optional<Responsable> findByNombreIgnoreCase(String nombre);

	boolean existsByNombreIgnoreCase(String nombre);

	boolean existsByNombreIgnoreCaseAndIdResponsableNot(String nombre, Integer idResponsable);
}
