package com.inventario.demo.interfaces;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.inventario.demo.modelo.Area;

public interface AreaRepository extends JpaRepository<Area, Integer> {

	List<Area> findAllByOrderByNombreAsc();

	List<Area> findByActivoTrueOrderByNombreAsc();

	Optional<Area> findByNombreIgnoreCase(String nombre);

	boolean existsByNombreIgnoreCase(String nombre);

	boolean existsByNombreIgnoreCaseAndIdAreaNot(String nombre, Integer idArea);

	boolean existsByNumero(String numero);

	boolean existsByNumeroAndIdAreaNot(String numero, Integer idArea);

	boolean existsByResponsableIdResponsableAndActivoTrue(Integer idResponsable);
}
