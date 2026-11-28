package ro.upb.resq.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.model.dto.CerereCoadaDto;
import ro.upb.resq.model.dto.DuplicatRequest;
import ro.upb.resq.model.dto.GrupDuplicatDto;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.GrupDuplicat;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.GrupDuplicatRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import java.util.Comparator;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Grupurile de posibile duplicate (SPEC 8.5). Le propune serviciul ML (Etapa 5);
 * nimic nu se unește automat: coordonatorul confirmă sau respinge.
 */
@Service
public class DuplicatService {

    private final GrupDuplicatRepository grupuri;
    private final EntityManager entityManager;
    private final PrioritateService prioritate;
    private final AuditService audit;
    private final Clock clock;

    public DuplicatService(GrupDuplicatRepository grupuri, EntityManager entityManager,
                           PrioritateService prioritate, AuditService audit, Clock clock) {
        this.grupuri = grupuri;
        this.entityManager = entityManager;
        this.prioritate = prioritate;
        this.audit = audit;
        this.clock = clock;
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
