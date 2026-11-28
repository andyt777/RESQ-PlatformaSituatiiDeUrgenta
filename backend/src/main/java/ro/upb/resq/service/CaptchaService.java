package ro.upb.resq.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import ro.upb.resq.config.ProtectieProperties;
import ro.upb.resq.exception.CaptchaInvalidException;
import ro.upb.resq.exception.PreaMulteCereriException;
import ro.upb.resq.model.dto.CaptchaDto;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Captcha simplu, propriu (SPEC 6.11): o întrebare aritmetică, răspunsul ținut pe server
 * cel mult 5 minute. Fiecare captcha se poate folosi o singură dată (se șterge la verificare).
 */
@Service
public class CaptchaService {

    /**
     * Plafon de memorie (~200 de octeți pe întrebare, deci ~20 MB). Cu limita de 30 de întrebări
     * pe IP la 10 minute, umplerea lui ar cere peste 3.000 de adrese IP diferite.
     */
    static final int MAXIM_ACTIVE = 100_000;

    /** Același mesaj pentru orice eșec: un robot nu poate deosebi captcha greșit de câmpul capcană. */
    public static final String MESAJ_ESEC = "Răspunsul la verificare este greșit sau a expirat. Cere o întrebare nouă.";

    private record Provocare(int raspuns, Instant expiraLa) {
    }

    private final Map<String, Provocare> active = new ConcurrentHashMap<>();
    private final ProtectieProperties config;
    private final Clock clock;

    public CaptchaService(ProtectieProperties config, Clock clock) {
        this.config = config;
        this.clock = clock;
    }

    public CaptchaDto genereaza() {
        if (active.size() >= MAXIM_ACTIVE) {
            curata();
            if (active.size() >= MAXIM_ACTIVE) {
                throw new PreaMulteCereriException("Serviciul de verificare este suprasolicitat. Încearcă din nou.");
            }
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int a = random.nextInt(1, 11);
        int b = random.nextInt(1, 11);
        boolean adunare = random.nextBoolean();
        // La scădere punem numărul mai mare primul, ca rezultatul să nu fie negativ.
        int primul = adunare ? a : Math.max(a, b);
        int alDoilea = adunare ? b : Math.min(a, b);
        int raspuns = adunare ? primul + alDoilea : primul - alDoilea;

        String id = UUID.randomUUID().toString();
        active.put(id, new Provocare(raspuns, clock.instant().plus(config.durataCaptcha())));
        return new CaptchaDto(id, primul + (adunare ? " + " : " - ") + alDoilea + " = ?");
    }

    /**
     * Verifică răspunsul. Captcha-ul se elimină ÎNAINTE de comparare, deci nu poate fi
     * refolosit nici dacă răspunsul a fost greșit. În profilul demo verificarea e oprită.
     */
    public void verifica(String id, Integer raspuns) {
        if (!config.captchaActiv()) {
            return;
        }
        if (id == null || raspuns == null) {
            throw new CaptchaInvalidException("Completează verificarea anti-robot.");
        }
        Provocare provocare = active.remove(id);
        if (provocare == null || clock.instant().isAfter(provocare.expiraLa()) || provocare.raspuns() != raspuns) {
            throw new CaptchaInvalidException(MESAJ_ESEC);
        }
    }

    /** Șterge periodic întrebările expirate care n-au primit niciodată răspuns. */
    @Scheduled(fixedDelayString = "PT5M")
    public void curata() {
        Instant acum = clock.instant();
        active.values().removeIf(p -> acum.isAfter(p.expiraLa()));
    }

    int numarActive() {
        return active.size();
    }
}
