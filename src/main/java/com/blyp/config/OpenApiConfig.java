package com.blyp.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configura la documentación OpenAPI / Swagger UI de la API de Blyp.
 * Accesible en {@code /swagger-ui/index.html} y {@code /v3/api-docs}.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Blyp API")
                        .description("API REST de Blyp — gestión del hogar: nevera, listas de la compra, " +
                                "tickets de gasto, recetas con IA y bot de Telegram.")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Blyp")
                                .email("general@blyp.com")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Token JWT obtenido en POST /api/auth/login. " +
                                        "Incluirlo como: Authorization: Bearer <token>")));
    }
}
