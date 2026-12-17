package ro.upb.resq.security.stocare;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Implementare în memorie pentru captcha (dev/test). */
@Component
@ConditionalOnProperty(name = "resq.stocare", havingValue = "memorie", matchIfMissing = true)
public class StocareCaptchaMemorie implements StocareCaptcha {

    private record Provocare(int raspuns, Instant expiraLa) {}

    private final Map<String, Provocare> active = new ConcurrentHashMap<>();

    @Override
    public void salveaza(String id, int raspuns, Duration ttl, Instant expiraLa) {
        active.put(id, new Provocare(raspuns, expiraLa));
    }

    @Override
    public Optional<Integer> consuma(String id, Instant acum) {
        Provocare p = active.remove(id);
        if (p == null || acum.isAfter(p.expiraLa())) {
            return Optional.empty();
        }
        return Optional.of(p.raspuns());
    }

    @Override
    public int numarActive() {
        return active.size();
    }

    @Override
    public void curata(Instant acum) {
        active.values().removeIf(p -> acum.isAfter(p.expiraLa()));
    }

    @Override
    public String numeImplementare() {
        return "MEMORIE";
    }
}
