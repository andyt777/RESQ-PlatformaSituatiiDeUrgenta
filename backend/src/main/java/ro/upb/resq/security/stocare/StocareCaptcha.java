package ro.upb.resq.security.stocare;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Interfață comună pentru stocarea provocărilor captcha (o singură folosire):
 * {@link StocareCaptchaMemorie} (dev/test) și {@link StocareCaptchaRedis} (producție multi-instanță).
 */
public interface StocareCaptcha {

    void salveaza(String id, int raspuns, Duration ttl, Instant expiraLa);

    Optional<Integer> consuma(String id, Instant acum);

    int numarActive();

    void curata(Instant acum);

    String numeImplementare();
}
