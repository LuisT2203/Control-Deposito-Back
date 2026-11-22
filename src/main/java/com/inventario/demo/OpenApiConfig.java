package com.inventario.demo;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * Documentación de la API (W1). Swagger queda disponible en desarrollo y
 * deshabilitado en producción desde {@code application-prod.properties}: los
 * endpoints siguen en el binario, pero no se publican.
 */
@Configuration
public class OpenApiConfig {

	private static final String ESQUEMA = "bearerAuth";

	@Bean
	OpenAPI depositoOpenAPI() {
		return new OpenAPI()
				.info(new Info()
						.title("Depósito del colegio · API")
						.version("1.0")
						.description("""
								Inventario del depósito de limpieza: kárdex valorizado por producto,
								lotes con vencimiento, entregas por área o al personal, devoluciones,
								bajas, ajustes y períodos por área.

								Todas las respuestas de éxito usan el sobre { "object": ..., "mensaje": "..." }.
								Los conflictos de negocio responden 409 y la falta de sesión, 401.

								Para probar: iniciar sesión en POST /api/usuario/login y pegar el
								token en «Authorize».
								"""))
				.addSecurityItem(new SecurityRequirement().addList(ESQUEMA))
				.components(new Components().addSecuritySchemes(ESQUEMA,
						new SecurityScheme()
								.name(ESQUEMA)
								.type(SecurityScheme.Type.HTTP)
								.scheme("bearer")
								.bearerFormat("JWT")));
	}
}
