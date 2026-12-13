package ro.upb.resq.ml;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configurarea integrării cu serviciul ML separat (SPEC 8.8).
 *
 * @param baseUrl             adresa serviciului ML
 * @param connectTimeout      cât așteptăm deschiderea conexiunii (implicit 500 ms)
 * @param readTimeout         cât așteptăm răspunsul la predicții (implicit 2 s)
 * @param reantrenareTimeout  cât așteptăm răspunsul la reantrenare, care e lentă (implicit 120 s)
 * @param token               secretul intern trimis în antetul X-Internal-Token (gol = fără antet)
 * @param activ               dacă false, backendul nu apelează deloc serviciul ML
 */
@ConfigurationProperties(prefix = "resq.ml")
public record MlProperties(
        String baseUrl,
        Duration connectTimeout,
        Duration readTimeout,
        Duration reantrenareTimeout,
        String token,
        boolean activ
) {
    public MlProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "http://localhost:8000";
        }
        if (connectTimeout == null) {
            connectTimeout = Duration.ofMillis(500);
        }
        if (readTimeout == null) {
            readTimeout = Duration.ofSeconds(2);
        }
        if (reantrenareTimeout == null) {
            reantrenareTimeout = Duration.ofSeconds(120);
        }
        token = token == null ? "" : token.trim();
    }

    /** Antetul intern se trimite doar dacă tokenul e configurat. */
    public boolean areToken() {
        return !token.isBlank();
    }

    /** Tokenul nu apare niciodată în log-uri sau mesaje de eroare. */
    @Override
    public String toString() {
        return "MlProperties[baseUrl=" + baseUrl + ", connectTimeout=" + connectTimeout
                + ", readTimeout=" + readTimeout + ", reantrenareTimeout=" + reantrenareTimeout
                + ", token=" + (areToken() ? "***" : "") + ", activ=" + activ + "]";
    }
}
