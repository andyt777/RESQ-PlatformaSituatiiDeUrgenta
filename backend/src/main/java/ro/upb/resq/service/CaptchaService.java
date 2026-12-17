package ro.upb.resq.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import ro.upb.resq.config.ProtectieProperties;
import ro.upb.resq.exception.CaptchaInvalidException;
import ro.upb.resq.exception.PreaMulteCereriException;
import ro.upb.resq.model.dto.CaptchaDto;
import ro.upb.resq.security.stocare.StocareCaptcha;
import ro.upb.resq.security.stocare.StocareCaptchaMemorie;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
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

    private final StocareCaptcha stocare;
    private final ProtectieProperties config;
    private final Clock clock;

    @Autowired
    public CaptchaService(ProtectieProperties config, Clock clock, StocareCaptcha stocare) {
        this.config = config;
        this.clock = clock;
        this.stocare = stocare == null ? new StocareCaptchaMemorie() : stocare;
    }

    public CaptchaService(ProtectieProperties config, Clock clock) {
        this(config, clock, new StocareCaptchaMemorie());
    }

    public CaptchaDto genereaza() {
        if (stocare.numarActive() >= MAXIM_ACTIVE) {
            curata();
            if (stocare.numarActive() >= MAXIM_ACTIVE) {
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
        Instant expiraLa = clock.instant().plus(config.durataCaptcha());
        stocare.salveaza(id, raspuns, config.durataCaptcha(), expiraLa);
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
        Optional<Integer> asteptat = stocare.consuma(id, clock.instant());
        if (asteptat.isEmpty() || asteptat.get().intValue() != raspuns.intValue()) {
            throw new CaptchaInvalidException(MESAJ_ESEC);
        }
    }

    /** Șterge periodic întrebările expirate care n-au primit niciodată răspuns. */
    @Scheduled(fixedDelayString = "PT5M")
    public void curata() {
        stocare.curata(clock.instant());
    }

    int numarActive() {
        return stocare.numarActive();
    }
}
