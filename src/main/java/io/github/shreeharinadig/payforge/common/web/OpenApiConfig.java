package io.github.shreeharinadig.payforge.common.web;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The title shown in Swagger UI. The endpoints themselves are read from the controllers. */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI payForgeOpenApi() {
        return new OpenAPI()
                // Adds the "Authorize" button, where a token from /api/v1/auth/login is pasted.
                .components(new Components().addSecuritySchemes("bearer", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"))
                .info(new Info()
                .title("PayForge API")
                .version("v1")
                .description("Payment gateway simulator. Pretend money and test data only."));
    }
}
