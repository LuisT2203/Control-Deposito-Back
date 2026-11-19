package com.inventario.demo.interfaces;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.inventario.demo.modelo.Persona;

public interface PersonaRepository extends JpaRepository<Persona, Integer> {

	List<Persona> findByActivoTrueOrderByNombreAsc();

	List<Persona> findAllByOrderByNombreAsc();

	Optional<Persona> findByNombreIgnoreCase(String nombre);

	boolean existsByNombreIgnoreCase(String nombre);

	boolean existsByNombreIgnoreCaseAndIdPersonaNot(String nombre, Integer idPersona);
}
