package com.inventario.demo.service;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.inventario.demo.interfaces.UsuarioRepository;
import com.inventario.demo.modelo.Usuario;

/**
 * Resuelve quién está operando, para que cada ficha guarde quién la modificó
 * (RNF06). Devuelve null cuando no hay sesión: las pruebas de servicio y las
 * migraciones no tienen usuario autenticado.
 */
@Component
public class AuditoriaService {

	private final UsuarioRepository usuarioRepository;

	public AuditoriaService(UsuarioRepository usuarioRepository) {
		this.usuarioRepository = usuarioRepository;
	}

	public Usuario usuarioActual() {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth == null || auth.getName() == null || auth.getName().isBlank()
				|| "anonymousUser".equals(auth.getName())) {
			return null;
		}
		return usuarioRepository.findByUsuario(auth.getName()).orElse(null);
	}
}
