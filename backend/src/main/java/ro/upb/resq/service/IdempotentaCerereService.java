package ro.upb.resq.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ValidationException;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import ro.upb.resq.model.dto.CerereCreataDto;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.CerereIdempotenta;
import ro.upb.resq.repository.CerereIdempotentaRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Gestionează cheile de idempotență (header {@code Idempotency-Key}) pentru {@code POST /api/cereri}:
 * validează formatul, citește rezultatele neexpirate în tranzacție nouă, salvează atomic cu cererea
 * și curăță periodic cheile expirate.
 */
@Service
public class IdempotentaCerereService {

    public static final Duration DURATA_VALABILITATE = Duration.ofHours(24);
    private static final Pattern FORMAT_CHEIE = Pattern.compile("^[A-Za-z0-9._-]{8,128}$");
    private static final Logger log = LoggerFactory.getLogger(IdempotentaCerereService.class);

    private final CerereIdempotentaRepository repository;
    private final ObjectMapper json;
    private final Clock clock;
    private final TransactionTemplate citireNoua;

    public IdempotentaCerereService(CerereIdempotentaRepository repository, ObjectMapper json, Clock clock,
                                    PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.json = json;
        this.clock = clock;
        this.citireNoua = new TransactionTemplate(transactionManager);
        this.citireNoua.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.citireNoua.setReadOnly(true);
    }

    /** Returnează cheia normalizată sau null dacă header-ul lipsește; respinge cheile malformate. */
    public String normalizeazaSiValideaza(String cheieBruta) {
        if (cheieBruta == null || cheieBruta.isBlank()) {
            return null;
        }
        String cheie = cheieBruta.trim();
        if (!FORMAT_CHEIE.matcher(cheie).matches()) {
            throw new ValidationException("Idempotency-Key: trebuie să aibă între 8 și 128 de caractere alfanumerice (._-).");
        }
        return cheie;
    }

    /**
     * Caută răspunsul salvat pentru o cheie neexpirată, într-o tranzacție separată (REQUIRES_NEW),
     * ca să vadă imediat rândul comis de un fir concurent după rollback-ul propriu.
     */
    public Optional<CerereCreataDto> gasesteValida(String cheie) {
        if (cheie == null) {
            return Optional.empty();
        }
        return citireNoua.execute(status -> repository.findByCheieIdempotenta(cheie)
                .filter(intrare -> !intrare.esteExpirataLa(LocalDateTime.now(clock)))
                .flatMap(this::deserializeaza));
    }

    /**
     * Salvează cheia și răspunsul în tranzacția curentă (cu flush imediat).
     * O coliziune concurentă aruncă DataIntegrityViolationException și anulează atomic cererea duplicată.
     */
    public void salveazaInTranzactiaCurenta(String cheie, CerereAjutor cerere, CerereCreataDto raspuns) {
        if (cheie == null) {
            return;
        }
        LocalDateTime acum = LocalDateTime.now(clock);
        repository.findByCheieIdempotenta(cheie).ifPresent(existenta -> {
            if (existenta.esteExpirataLa(acum)) {
                repository.delete(existenta);
                repository.flush();
            }
        });
        String payload = serializeaza(raspuns);
        repository.saveAndFlush(new CerereIdempotenta(cheie, cerere, payload, acum, acum.plus(DURATA_VALABILITATE)));
    }

    /** Curăță zilnic cheile de idempotență expirate, protejat cu ShedLock pe mai multe instanțe. */
    @Scheduled(cron = "0 30 3 * * *")
    @SchedulerLock(name = "curataIdempotentaCereri", lockAtLeastFor = "1m", lockAtMostFor = "10m")
    @Transactional
    public void ruleazaCuratareExpirate() {
        curataExpirate();
    }

    @Transactional
    public long curataExpirate() {
        long sterse = repository.deleteByExpiraLaBefore(LocalDateTime.now(clock));
        if (sterse > 0) {
            log.info("Au fost curățate {} chei de idempotență expirate.", sterse);
        }
        return sterse;
    }

    private String serializeaza(CerereCreataDto raspuns) {
        try {
            return json.writeValueAsString(raspuns);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Nu s-a putut serializa răspunsul de idempotență.", e);
        }
    }

    private Optional<CerereCreataDto> deserializeaza(CerereIdempotenta intrare) {
        try {
            return Optional.of(json.readValue(intrare.getRaspunsJson(), CerereCreataDto.class));
        } catch (JsonProcessingException e) {
            log.warn("Răspunsul de idempotență corupt pentru cheia {}: {}", intrare.getCheieIdempotenta(), e.getMessage());
            return Optional.empty();
        }
    }
}
