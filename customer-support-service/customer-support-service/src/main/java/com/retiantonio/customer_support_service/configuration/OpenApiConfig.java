package com.retiantonio.customer_support_service.configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info().title("Customer Support Service API").version("1.0")
                        .description("Dev: click Authorize and fill X-User-Id + X-User-Role "
                                + "(simulates what Traefik ForwardAuth injects)."))
                .components(new Components()
                        .addSecuritySchemes("userId", header("X-User-Id"))
                        .addSecuritySchemes("userRole", header("X-User-Role")))
                .addSecurityItem(new SecurityRequirement().addList("userId").addList("userRole"));
    }

    private SecurityScheme header(String name) {
        return new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                .in(SecurityScheme.In.HEADER).name(name);
    }
}
