package ro.upb.resq.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.ml.GrupDuplicatMlDto;
import ro.upb.resq.ml.MlClient;
import ro.upb.resq.model.dto.CerereCoadaDto;
import ro.upb.resq.model.dto.DuplicatRequest;
import ro.upb.resq.model.dto.GrupDuplicatDto;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.GrupDuplicat;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.GrupDuplicatRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Grupurile de posibile duplicate (SPEC 8.5). Le propune serviciul ML;
 * nimic nu se unește automat: coordonatorul confirmă sau respinge.
 */
@Service
public class DuplicatService {

    private static final Logger log = LoggerFactory.getLogger(DuplicatService.class);

    private final GrupDuplicatRepository grupuri;
    private final CerereAjutorRepository cereri;
    private final MlClient mlClient;
    private final EntityManager entityManager;
    private final PrioritateService prioritate;
    private final AuditService audit;
    private final Clock clock;

    public DuplicatService(GrupDuplicatRepository grupuri, CerereAjutorRepository cereri, MlClient mlClient,
                           EntityManager entityManager, PrioritateService prioritate, AuditService audit, Clock clock) {
        this.grupuri = grupuri;
        this.cereri = cereri;
        this.mlClient = mlClient;
        this.entityManager = entityManager;
        this.prioritate = prioritate;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * Apelează serviciul ML pentru cererile NOUA din județ și creează GrupDuplicat pentru
     * perechile/grupurile detectate care nu sunt deja grupate (SPEC 8.5).
     */
    @Transactional
    public void detecteazaPentruJudet(Long judetId) {
        List<CerereAjutor> noi = cereri.findByJudetIdAndStatus(judetId, StatusCerere.NOUA);
        if (noi.size() < 2) {
            return;
        }
        Map<Long, CerereAjutor> dupaId = new HashMap<>();
        List<Map<String, Object>> payload = noi.stream().map(c -> {
            dupaId.put(c.getId(), c);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", c.getId());
            item.put("latitudine", c.getLatitudine());
            item.put("longitudine", c.getLongitudine());
            item.put("dataCreare", c.getDataCreare().toString());
            item.put("descriere", c.getDescriere());
            return item;
        }).toList();

        List<GrupDuplicatMlDto> detectate;
        try {
            detectate = mlClient.detecteazaDuplicate(payload);
        } catch (RuntimeException ex) {
            log.warn("Detectarea duplicatelor prin ML a eșuat: {}", ex.getMessage());
            return;
        }

        for (GrupDuplicatMlDto gMl : detectate) {
            List<CerereAjutor> candidate = gMl.getCereriIds().stream()
                    .map(dupaId::get)
                    .filter(c -> c != null && c.getStatus() == StatusCerere.NOUA)
                    .toList();
            if (candidate.size() < 2) {
                continue;
            }
            // Dacă există deja un grup nerezolvat pe una dintre cereri, atașăm doar cererile noi negrupate
            GrupDuplicat existent = candidate.stream()
                    .map(CerereAjutor::getGrupDuplicat)
                    .filter(g -> g != null && !g.esteRezolvat())
                    .findFirst()
                    .orElse(null);

            if (existent != null) {
                candidate.stream()
                        .filter(c -> c.getGrupDuplicat() == null)
                        .forEach(existent::adaugaCerere);
            } else {
                List<CerereAjutor> negrupate = candidate.stream()
                        .filter(c -> c.getGrupDuplicat() == null)
                        .toList();
                if (negrupate.size() >= 2) {
                    GrupDuplicat nou = new GrupDuplicat();
                    negrupate.forEach(nou::adaugaCerere);
                    grupuri.save(nou);
                }
            }
        }
    }

    @Transactional(readOnly = true)
    public List<GrupDuplicatDto> nerezolvate() {
        LocalDateTime acum = LocalDateTime.now(clock);
        return grupuri.findNerezolvate().stream()
                .map(g -> new GrupDuplicatDto(g.getId(), g.getDataCreare(), g.getCereri().stream()
                        .map(c -> CerereCoadaDto.din(c, prioritate.scor(c, acum), prioritate.minuteAsteptare(c, acum)))
                        .toList()))
                .toList();
    }

    @Transactional
    public void rezolva(Long grupId, DuplicatRequest decizie) {
        GrupDuplicat grup = grupuri.findById(grupId)
                .orElseThrow(() -> new ResursaInexistentaException("Grup de duplicate", grupId));
        if (grup.esteRezolvat()) {
            throw new TranzitieInvalidaException("Grupul a fost deja unit.");
        }
        // Cererile grupului sunt deja în sesiune, deci o interogare cu FOR UPDATE ar întoarce obiectele
        // vechi din memorie. refresh(..., PESSIMISTIC_WRITE) le recitește din bază ȘI le blochează
        // (în ordinea id-ului), ca verificarea „toate sunt NOUA” să nu fie depășită de o alocare concurentă.
        grup.getCereri().stream()
                .sorted(Comparator.comparing(CerereAjutor::getId))
                .forEach(c -> entityManager.refresh(c, LockModeType.PESSIMISTIC_WRITE));
        if (decizie.isRespinge()) {
            respinge(grup);
        } else {
            uneste(grup, decizie.getCerereReprezentativaId());
        }
    }

    private void respinge(GrupDuplicat grup) {
        List<Long> ids = grup.getCereri().stream().map(CerereAjutor::getId).toList();
        grup.elibereazaCereri();
        grupuri.delete(grup);
        audit.inregistreaza(TipActiune.UNIRE_DUPLICATE, "GrupDuplicat", grup.getId(),
                detalii("rezultat", "RESPINSA", "cereri", ids));
    }

    /** Cererea aleasă rămâne în coadă; celelalte devin DUPLICAT. */
    private void uneste(GrupDuplicat grup, Long reprezentativaId) {
        CerereAjutor reprezentativa = grup.getCereri().stream()
                .filter(c -> c.getId().equals(reprezentativaId))
                .findFirst()
                .orElseThrow(() -> new TranzitieInvalidaException("Cererea aleasă nu face parte din acest grup."));
        if (grup.getCereri().stream().anyMatch(c -> c.getStatus() != StatusCerere.NOUA)) {
            throw new TranzitieInvalidaException("Doar cererile NOUA pot fi unite (una a fost deja alocată sau rezolvată).");
        }
        grup.getCereri().stream()
                .filter(c -> c != reprezentativa)
                .forEach(c -> c.setStatus(StatusCerere.DUPLICAT));
        grup.setCerereReprezentativa(reprezentativa);
        audit.inregistreaza(TipActiune.UNIRE_DUPLICATE, "GrupDuplicat", grup.getId(), detalii(
                "rezultat", "UNITA", "reprezentativa", reprezentativa.getId(),
                "duplicate", grup.getCereri().stream().filter(c -> c != reprezentativa).map(CerereAjutor::getId).toList()));
    }
}
