package ro.upb.resq.security.stocare;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** Implementare distribuită pe Redis pentru captcha (GETDEL atomic + TTL). */
@Component
@ConditionalOnProperty(name = "resq.stocare", havingValue = "redis")
public class StocareCaptchaRedis implements StocareCaptcha {

    private static final String PREFIX = "resq:captcha:";
    private final StringRedisTemplate redis;

    public StocareCaptchaRedis(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void salveaza(String id, int raspuns, Duration ttl, Instant expiraLa) {
        redis.opsForValue().set(PREFIX + id, String.valueOf(raspuns), ttl);
    }

    @Override
    public Optional<Integer> consuma(String id, Instant acum) {
        String val = redis.opsForValue().getAndDelete(PREFIX + id);
        if (val == null || val.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Integer.parseInt(val.trim()));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    @Override
    public int numarActive() {
        return 0; // Redis gestionează capacitatea și TTL-ul
    }

    @Override
    public void curata(Instant acum) {
        // Expirarea automată TTL din Redis gestionează curățenia.
    }

    @Override
    public String numeImplementare() {
        return "REDIS";
    }
}
