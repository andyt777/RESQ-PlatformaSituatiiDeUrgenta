package ro.upb.resq.ml;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Configurarea integrării cu serviciul ML separat (SPEC 8.8). */
@ConfigurationProperties(prefix = "resq.ml")
public record MlProperties(
        String baseUrl,
        Duration timeout,
        boolean activ
) {
    public MlProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "http://localhost:8000";
        }
        if (timeout == null) {
            timeout = Duration.ofSeconds(2);
        }
    }
}
