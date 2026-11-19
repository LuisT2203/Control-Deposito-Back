package com.inventario.demo.interfaces;

import org.springframework.data.jpa.repository.JpaRepository;

import com.inventario.demo.modelo.Entrega;

public interface EntregaRepository extends JpaRepository<Entrega, Integer> {
}
