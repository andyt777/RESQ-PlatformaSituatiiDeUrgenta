package ro.upb.resq.service;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.model.dto.LoginDto;
import ro.upb.resq.model.entity.RefreshToken;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.repository.RefreshTokenRepository;
import ro.upb.resq.repository.UtilizatorRepository;
import ro.upb.resq.security.JwtUtil;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Gestiunea tokenurilor de reînnoire (refresh token rotation) stocate ca hash SHA-256 în baza de date
 * și transmise browserului exclusiv prin cookie {@code HttpOnly; SameSite=Strict} (Etapa 7).
 */
@Service
public class RefreshTokenService {

    public static final int ZILE_VALABILITATE = 7;
    public static final String NUME_COOKIE = "resq_refresh";
    public static final String NUME_COOKIE_CSRF = "resq_csrf";

    public record RezultatRefresh(LoginDto sesiune, String refreshTokenBrut, String csrfToken) {}

    private final RefreshTokenRepository repo;
    private final UtilizatorRepository utilizatori;
    private final JwtUtil jwtUtil;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public RefreshTokenService(RefreshTokenRepository repo, UtilizatorRepository utilizatori,
                               JwtUtil jwtUtil, Clock clock) {
        this.repo = repo;
        this.utilizatori = utilizatori;
        this.jwtUtil = jwtUtil;
        this.clock = clock;
    }

    @Transactional
    public String emitePentruUtilizatorId(Long utilizatorId) {
        Utilizator u = utilizatori.findById(utilizatorId)
                .orElseThrow(() -> new BadCredentialsException("Utilizator inexistent."));
        return emite(u);
    }

    @Transactional
    public String emite(Utilizator utilizator) {
        String brut = genereazaTokenAleator();
        LocalDateTime acum = LocalDateTime.now(clock);
        repo.save(new RefreshToken(hashSha256(brut), utilizator, acum, acum.plusDays(ZILE_VALABILITATE)));
        return brut;
    }

    public String genereazaCsrfToken() {
        return genereazaTokenAleator();
    }

    /** Validează cookie-ul de refresh, îl rotește (revocă pe cel vechi) și emite un nou JWT scurt. */
    @Transactional
    public RezultatRefresh reinoieste(String tokenBrut) {
        if (tokenBrut == null || tokenBrut.isBlank()) {
            throw new BadCredentialsException("Refresh token lipsă.");
        }
        RefreshToken existent = repo.findByTokenHashCuUtilizator(hashSha256(tokenBrut.trim()))
                .orElseThrow(() -> new BadCredentialsException("Refresh token invalid."));
        LocalDateTime acum = LocalDateTime.now(clock);
        if (existent.isRevocat() || existent.getExpiraLa().isBefore(acum)) {
            throw new BadCredentialsException("Refresh token revocat sau expirat.");
        }
        existent.setRevocat(true);
        Utilizator u = existent.getUtilizator();
        String tokenNou = emite(u);
        LoginDto sesiune = new LoginDto(jwtUtil.genereaza(u), jwtUtil.expiraLa(clock.instant()),
                u.getId(), u.getNume(), u.getEmail(), u.getRol());
        return new RezultatRefresh(sesiune, tokenNou, genereazaCsrfToken());
    }

    @Transactional
    public void revocaToatePentru(Long utilizatorId) {
        repo.revocaToatePentruUtilizator(utilizatorId);
    }

    private String genereazaTokenAleator() {
        byte[] octeti = new byte[32];
        random.nextBytes(octeti);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(octeti);
    }

    public static String hashSha256(String valoare) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(valoare.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponibil.", e);
        }
    }
}
