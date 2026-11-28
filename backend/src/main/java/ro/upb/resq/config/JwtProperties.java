package ro.upb.resq.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Configurarea JWT (prefix „resq.jwt”). Secretul vine din variabila de mediu JWT_SECRET.
 *
 * @param secret                cheia HMAC, minim 32 de octeți
 * @param valabilitate          cât timp e valid un token
 * @param permiteSecretTemporar doar pentru dev: dacă secretul lipsește, se generează unul
 *                              aleator la pornire (tokenurile nu supraviețuiesc unei reporniri)
 */
@ConfigurationProperties("resq.jwt")
public record JwtProperties(
        String secret,
        @DefaultValue("8h") Duration valabilitate,
        @DefaultValue("false") boolean permiteSecretTemporar) {
}
