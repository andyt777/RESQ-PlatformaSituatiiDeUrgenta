package ro.upb.resq.service;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.repository.CerereAjutorRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Politica de retenție a datelor personale (IMPLEMENTARE.md — Etapa 7):
 * după 90 de zile de la rezolvarea unei cereri, descrierea, adresa, numele/contactele raportorului
 * se anonimizează, iar coordonatele se rotunjesc la ~1 km (2 zecimale); statisticile rămân intacte.
 */
@Service
public class RetentieDateService {

    public static final int ZILE_RETENTIE = 90;
    public static final String TEXT_ANONIMIZAT = "[ANONIMIZAT — retenție 90 zile]";

    private static final Logger log = LoggerFactory.getLogger(RetentieDateService.class);

    private final CerereAjutorRepository cereri;
    private final Clock clock;

    public RetentieDateService(CerereAjutorRepository cereri, Clock clock) {
        this.cereri = cereri;
        this.clock = clock;
    }

    @Scheduled(cron = "0 30 3 * * *")
    @SchedulerLock(name = "retentieAnonimizareCereri90Zile", lockAtLeastFor = "PT1M", lockAtMostFor = "PT30M")
    @Transactional
    public void ruleazaJobRetentie() {
        anonimizeazaCereriExpirate();
    }

    @Transactional
    public int anonimizeazaCereriExpirate() {
        LocalDateTime acum = LocalDateTime.now(clock);
        LocalDateTime limita = acum.minusDays(ZILE_RETENTIE);
        List<CerereAjutor> candidate = cereri.findAll().stream()
                .filter(c -> c.getStatus() == StatusCerere.REZOLVATA)
                .filter(c -> c.getAnonimizataLa() == null)
                .filter(c -> c.getDataRezolvare() != null && c.getDataRezolvare().isBefore(limita))
                .toList();
        for (CerereAjutor c : candidate) {
            c.anonimizeaza(acum, TEXT_ANONIMIZAT);
        }
        if (!candidate.isEmpty()) {
            log.info("Retenție 90 zile: {} cereri rezolvate au fost anonimizate (statisticile au fost păstrate).",
                    candidate.size());
        }
        return candidate.size();
    }
}
