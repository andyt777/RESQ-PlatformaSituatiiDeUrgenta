package ro.upb.resq.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentația Swagger: http://localhost:8080/swagger-ui.html
 * Butonul „Authorize” primește tokenul de la POST /api/auth/login.
 */
@Configuration
public class OpenApiConfig {

    private static final String SCHEMA_JWT = "bearerJwt";

    @Bean
    public OpenAPI resqOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("ResQ API")
                        .version("0.3.0")
                        .description("Coordonarea resurselor în situații de urgență: adăposturi, stocuri, "
                                + "cereri de ajutor, alocare, misiuni. Proiect Java UPB FIIR."))
                .components(new Components().addSecuritySchemes(SCHEMA_JWT, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(SCHEMA_JWT));
    }
}
