package ro.upb.resq.service;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.ai.AnonimizatorText;
import ro.upb.resq.ai.VectorizatorLocal;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.entity.Incident;
import ro.upb.resq.model.entity.RaportPostIncident;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.model.enums.TipIncident;
import ro.upb.resq.repository.IncidentRepository;
import ro.upb.resq.repository.RaportPostIncidentRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Rapoarte post-incident („lecții din incidentele trecute”): anonimizate înainte de indexare,
 * izolate strict pe județele coordonatorului și cu retenție de 90 de zile.
 */
@Service
public class RaportPostIncidentService {

    public static final int RETENTIE_ZILE = 90;

    private final RaportPostIncidentRepository rapoarte;
    private final IncidentRepository incidente;
    private final AnonimizatorText anonimizator;
    private final VectorizatorLocal vectorizator;
    private final ScopingJudetService scoping;
    private final UtilizatorCurent utilizatorCurent;
    private final AuditService audit;
    private final Clock clock;

    public RaportPostIncidentService(RaportPostIncidentRepository rapoarte,
                                     IncidentRepository incidente,
                                     AnonimizatorText anonimizator,
                                     VectorizatorLocal vectorizator,
                                     ScopingJudetService scoping,
                                     UtilizatorCurent utilizatorCurent,
                                     AuditService audit,
                                     Clock clock) {
        this.rapoarte = rapoarte;
        this.incidente = incidente;
        this.anonimizator = anonimizator;
        this.vectorizator = vectorizator;
        this.scoping = scoping;
        this.utilizatorCurent = utilizatorCurent;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public RaportDto salveaza(Long incidentId, String ceAMers, String ceNuAMers, String ceSchimbam) {
        Incident incident = incidente.findById(incidentId)
                .orElseThrow(() -> new ResursaInexistentaException("Incident", incidentId));
        scoping.verificaAccesJudet(incident.getJudet().getCod());

        String ceM = anonimizator.anonimizeaza(ceAMers);
        String ceN = anonimizator.anonimizeaza(ceNuAMers);
        String ceS = anonimizator.anonimizeaza(ceSchimbam);
        String textIndex = incident.getNume() + " (" + incident.getTip().name() + ", "
                + incident.getJudet().getCod() + "). Ce a mers: " + ceM
                + ". Ce nu a mers: " + ceN + ". Ce schimbăm: " + ceS;
        String vecJson = vectorizator.serializeazaVector(vectorizator.vectorizeaza(textIndex));

        LocalDateTime acum = LocalDateTime.now(clock);
        LocalDateTime expira = acum.plusDays(RETENTIE_ZILE);
        Utilizator autor = utilizatorCurent.obtine();

        RaportPostIncident raport = rapoarte.findByIncidentId(incidentId).orElse(null);
        if (raport == null) {
            raport = rapoarte.save(new RaportPostIncident(
                    incident, incident.getJudet(), ceM, ceN, ceS, textIndex, vecJson, autor, acum, expira));
        } else {
            raport.actualizeaza(ceM, ceN, ceS, textIndex, vecJson, expira);
        }

        audit.inregistreaza(TipActiune.RAPORT_POST_INCIDENT, "RaportPostIncident", raport.getId(),
                detalii("incidentId", incidentId, "judet", incident.getJudet().getCod()));
        return toDto(raport);
    }

    @Transactional(readOnly = true)
    public List<RaportDto> listeazaAccesibile() {
        return incarcaRapoarteAccesibile().stream().map(RaportPostIncidentService::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<LectieGasita> cautaLectii(String interogare, int topK) {
        if (interogare == null || interogare.isBlank()) {
            return List.of();
        }
        double[] vecQ = vectorizator.vectorizeaza(interogare);
        return incarcaRapoarteAccesibile().stream()
                .map(r -> {
                    String tokeni = vectorizator.serializeazaTokeni(r.getTextAnonimizat());
                    double scor = vectorizator.scorHibrid(interogare, vecQ, r.getVectorJson(), tokeni);
                    return new LectieGasita(
                            r.getIncident().getId(),
                            r.getIncident().getNume(),
                            r.getIncident().getTip().name(),
                            r.getJudet().getCod(),
                            r.getCeNuAMers(),
                            r.getCeSchimbam(),
                            r.getCreatLa(),
                            Math.round(scor * 1000.0) / 1000.0
                    );
                })
                .filter(l -> l.scor() >= 0.20)
                .sorted(Comparator.comparingDouble(LectieGasita::scor).reversed())
                .limit(Math.max(1, topK))
                .toList();
    }

    /** Lecții relevante din incidente similare (același tip), afișate de Grivei coordonatorului. */
    @Transactional(readOnly = true)
    public List<LectieGasita> lectiiPentruTipIncident(TipIncident tip) {
        return incarcaRapoarteAccesibile().stream()
                .filter(r -> r.getIncident().getTip() == tip)
                .limit(3)
                .map(r -> new LectieGasita(
                        r.getIncident().getId(),
                        r.getIncident().getNume(),
                        r.getIncident().getTip().name(),
                        r.getJudet().getCod(),
                        r.getCeNuAMers(),
                        r.getCeSchimbam(),
                        r.getCreatLa(),
                        1.0
                ))
                .toList();
    }

    @Scheduled(cron = "0 15 3 * * *")
    @SchedulerLock(name = "curataRapoartePostIncidentExpirate", lockAtLeastFor = "PT1M", lockAtMostFor = "PT10M")
    @Transactional
    public void ruleazaCuratareRapoarteExpirate() {
        curataExpirate();
    }

    @Transactional
    public long curataExpirate() {
        return rapoarte.deleteByExpiraLaBefore(LocalDateTime.now(clock));
    }

    private List<RaportPostIncident> incarcaRapoarteAccesibile() {
        LocalDateTime acum = LocalDateTime.now(clock);
        Set<String> permise = scoping.judetePermise();
        if (permise == null) {
            return rapoarte.findByExpiraLaAfterOrderByCreatLaDesc(acum);
        }
        if (permise.isEmpty()) {
            return List.of();
        }
        return rapoarte.findByJudetCodInAndExpiraLaAfterOrderByCreatLaDesc(permise, acum);
    }

    private static RaportDto toDto(RaportPostIncident r) {
        return new RaportDto(
                r.getId(),
                r.getIncident().getId(),
                r.getIncident().getNume(),
                r.getIncident().getTip().name(),
                r.getJudet().getCod(),
                r.getCeAMers(),
                r.getCeNuAMers(),
                r.getCeSchimbam(),
                r.getCreatDe() == null ? "Coordonator" : r.getCreatDe().getNume(),
                r.getCreatLa(),
                r.getExpiraLa()
        );
    }

    public record RaportDto(
            Long id,
            Long incidentId,
            String incidentNume,
            String tipIncident,
            String judetCod,
            String ceAMers,
            String ceNuAMers,
            String ceSchimbam,
            String autorNume,
            LocalDateTime creatLa,
            LocalDateTime expiraLa
    ) {
    }

    public record LectieGasita(
            Long incidentId,
            String incidentNume,
            String tipIncident,
            String judetCod,
            String ceNuAMers,
            String ceSchimbam,
            LocalDateTime creatLa,
            double scor
    ) {
    }
}
