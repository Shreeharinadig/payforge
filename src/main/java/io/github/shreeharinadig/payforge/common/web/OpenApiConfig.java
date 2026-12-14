package io.github.shreeharinadig.payforge.common.web;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The title shown in Swagger UI. The endpoints themselves are read from the controllers. */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI payForgeOpenApi() {
        return new OpenAPI().info(new Info()
                .title("PayForge API")
                .version("v1")
                .description("Payment gateway simulator. Pretend money and test data only."));
    }
}
