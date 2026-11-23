package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

/** H1 y H2: el tipo de token y la versión del usuario se validan (auditoría W4). */
class JwtUtilServiceTest {

	private JwtUtilService service;
	private UserDetails usuario;

	@BeforeEach
	void setUp() {
		service = new JwtUtilService();
		String secreto = Base64.getEncoder().encodeToString(new byte[48]);
		ReflectionTestUtils.setField(service, "jwtSecretBase64", secreto);
		service.validarClave();
		usuario = User.withUsername("hermana").password("x").authorities("ROLE_ADMIN").build();
	}

	@Test
	void elTokenDeAccesoNoSirveComoRefresco_h1() {
		String acceso = service.generateToken(usuario, "admin", 0);

		assertTrue(service.validateAccessToken(acceso, usuario, 0));
		assertFalse(service.validateRefreshToken(acceso, usuario, 0));
	}

	@Test
	void elTokenDeRefrescoNoSirveComoAcceso_h1() {
		String refresco = service.generateRefreshToken(usuario, "admin", 0);

		assertTrue(service.validateRefreshToken(refresco, usuario, 0));
		assertFalse(service.validateAccessToken(refresco, usuario, 0));
	}

	@Test
	void unCambioDeClaveInvalidaLosTokensAnteriores_h2() {
		String acceso = service.generateToken(usuario, "admin", 0);

		assertFalse(service.validateAccessToken(acceso, usuario, 1));
	}

	@Test
	void elTokenDeOtroUsuarioSeRechaza() {
		String acceso = service.generateToken(usuario, "admin", 0);
		UserDetails otro = User.withUsername("mary").password("x").authorities("ROLE_USER").build();

		assertFalse(service.validateAccessToken(acceso, otro, 0));
	}
}
