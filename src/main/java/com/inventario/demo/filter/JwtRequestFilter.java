package com.inventario.demo.filter;

import java.io.IOException;

import org.springframework.context.annotation.Lazy;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.inventario.demo.interfaces.UsuarioRepository;
import com.inventario.demo.modelo.Usuario;
import com.inventario.demo.service.JwtUtilService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Autentica solo con tokens de acceso de la versión vigente del usuario. Un
 * token de refresco no sirve como acceso y un token anterior a un cambio de
 * clave se rechaza (H1 y H2 de la auditoría).
 */
@Component
public class JwtRequestFilter extends OncePerRequestFilter {

	private final UserDetailsService userDetailsService;
	private final JwtUtilService jwtUtilService;
	private final UsuarioRepository usuarioRepository;

	public JwtRequestFilter(@Lazy UserDetailsService userDetailsService, JwtUtilService jwtUtilService,
			UsuarioRepository usuarioRepository) {
		this.userDetailsService = userDetailsService;
		this.jwtUtilService = jwtUtilService;
		this.usuarioRepository = usuarioRepository;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {
		String authorizationHeader = request.getHeader("Authorization");
		try {
			if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
				String jwt = authorizationHeader.substring(7);
				String username = jwtUtilService.extractUsername(jwt);
				if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
					UserDetails userDetails = userDetailsService.loadUserByUsername(username);
					Integer version = usuarioRepository.findByUsuario(username)
							.map(Usuario::getTokenVersion)
							.orElse(null);
					if (version != null && userDetails.isEnabled()
							&& jwtUtilService.validateAccessToken(jwt, userDetails, version)) {
						UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(
								userDetails, null, userDetails.getAuthorities());
						authenticationToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
						SecurityContextHolder.getContext().setAuthentication(authenticationToken);
					}
				}
			}
		} catch (Exception e) {
			SecurityContextHolder.clearContext();
		}
		filterChain.doFilter(request, response);
	}
}
