package com.inventario.demo.service;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.inventario.demo.interfaces.UsuarioRepository;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.utils.ReglaNegocioException;

import org.springframework.http.HttpStatus;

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

	public boolean esAdmin() {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		return auth != null && auth.getAuthorities().stream()
				.anyMatch(autoridad -> "ROLE_ADMIN".equals(autoridad.getAuthority()));
	}

	/**
	 * Devuelve el usuario que opera, o corta con 403 si no es ADMIN. Se usa en
	 * las operaciones que no son para todos (D36, RN19): el filtro de seguridad
	 * ya lo impide, pero así la regla también se prueba en el servicio.
	 */
	public Usuario exigirAdmin() {
		if (!esAdmin()) {
			throw new ReglaNegocioException("Esta operación es solo para la hermana",
					HttpStatus.FORBIDDEN);
		}
		Usuario usuario = usuarioActual();
		if (usuario == null) {
			throw new ReglaNegocioException("No hay una sesión activa", HttpStatus.FORBIDDEN);
		}
		return usuario;
	}
}
