package ro.upb.resq.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ro.upb.resq.config.JwtProperties;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.Rol;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

/** Generează și validează tokenurile JWT (HMAC-SHA256). */
@Component
public class JwtUtil {

    /** HS256 cere o cheie de cel puțin 256 de biți. */
    public static final int LUNGIME_MINIMA_SECRET = 32;
    private static final String CLAIM_EMAIL = "email";
    private static final String CLAIM_ROL = "rol";
    private static final String CLAIM_VERSIUNE = "ver";

    private static final Logger log = LoggerFactory.getLogger(JwtUtil.class);

    private final SecretKey cheie;
    private final JwtProperties config;
    private final Clock clock;

    public JwtUtil(JwtProperties config, Clock clock) {
        this.config = config;
        this.clock = clock;
        this.cheie = Keys.hmacShaKeyFor(octetiSecret(config));
    }

    /** Validarea secretului la pornire: aplicația nu pornește cu un secret lipsă sau prea scurt. */
    private static byte[] octetiSecret(JwtProperties config) {
        String secret = config.secret();
        if (secret == null || secret.isBlank()) {
            if (!config.permiteSecretTemporar()) {
                throw new IllegalStateException("Lipsește JWT_SECRET (resq.jwt.secret).");
            }
            log.warn("JWT_SECRET lipsește: se folosește un secret temporar. Tokenurile se pierd la repornire.");
            byte[] aleator = new byte[LUNGIME_MINIMA_SECRET];
            new SecureRandom().nextBytes(aleator);
            return aleator;
        }
        byte[] octeti = secret.getBytes(StandardCharsets.UTF_8);
        if (octeti.length < LUNGIME_MINIMA_SECRET) {
            throw new IllegalStateException("JWT_SECRET trebuie să aibă cel puțin " + LUNGIME_MINIMA_SECRET + " de octeți.");
        }
        return octeti;
    }

    public String genereaza(Utilizator utilizator) {
        Instant acum = clock.instant();
        return Jwts.builder()
                .subject(String.valueOf(utilizator.getId()))
                .claim(CLAIM_EMAIL, utilizator.getEmail())
                .claim(CLAIM_ROL, utilizator.getRol().name())
                .claim(CLAIM_VERSIUNE, utilizator.getVersiuneToken())
                .issuedAt(Date.from(acum))
                .expiration(Date.from(expiraLa(acum)))
                .signWith(cheie)
                .compact();
    }

    public Instant expiraLa(Instant emis) {
        return emis.plus(config.valabilitate());
    }

    /** Token valid → identitatea; semnătură greșită, expirat sau malformat → gol. */
    public Optional<UtilizatorAutentificat> valideaza(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(cheie)
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            Integer versiune = claims.get(CLAIM_VERSIUNE, Integer.class);
            if (versiune == null) {
                return Optional.empty(); // token emis înainte de versionare: nu mai e acceptat
            }
            return Optional.of(new UtilizatorAutentificat(Long.valueOf(claims.getSubject()),
                    claims.get(CLAIM_EMAIL, String.class), Rol.valueOf(claims.get(CLAIM_ROL, String.class)), versiune));
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Token JWT respins: {}", e.getMessage());
            return Optional.empty();
        }
    }
}
