package com.inventario.demo.interfaces;

import org.springframework.data.jpa.repository.JpaRepository;

import com.inventario.demo.modelo.Ingreso;

public interface IngresoRepository extends JpaRepository<Ingreso, Integer> {
}
