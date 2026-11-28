package ro.upb.resq.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Documentația Swagger: http://localhost:8080/swagger-ui.html */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI resqOpenApi() {
        return new OpenAPI().info(new Info()
                .title("ResQ API")
                .version("0.2.0")
                .description("Coordonarea resurselor în situații de urgență: adăposturi, stocuri, "
                        + "cereri de ajutor. Proiect Java UPB FIIR."));
    }
}
