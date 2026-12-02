/** Purpose: OpenAPI 3 & Swagger UI Bearer JWT config | Caller: Springdoc | Deps: io.swagger.v3.oas | Public API: splitBillOpenApi() | Side Effects: Exposes /swagger-ui.html and /v3/api-docs. */
package com.allobank.splitbill.api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI splitBillOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Allo Bank Split Bill API")
                        .version("v1")
                        .description("Split Bill REST API with DDD, BigDecimal ledger, idempotency, BOLA JWT auth, and Vault callbacks"))
                .components(new Components().addSecuritySchemes("BearerAuth",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
