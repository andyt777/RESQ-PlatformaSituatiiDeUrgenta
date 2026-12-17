package ro.upb.resq.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import ro.upb.resq.ai.DetectorPromptInjection;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.ml.GrupDuplicatMlDto;
import ro.upb.resq.ml.MlClient;
import ro.upb.resq.model.dto.CerereCoadaDto;
import ro.upb.resq.model.dto.DuplicatRequest;
import ro.upb.resq.model.dto.GrupDuplicatDto;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.DuplicatRespins;
import ro.upb.resq.model.entity.GrupDuplicat;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.DuplicatRespinsRepository;
import ro.upb.resq.repository.GrupDuplicatRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Grupurile de posibile duplicate (SPEC 8.5). Le propune serviciul ML;
 * nimic nu se unește automat: coordonatorul confirmă sau respinge.
 * O respingere este definitivă: perechile respinse nu mai sunt propuse niciodată împreună.
 */
@Service
public class DuplicatService {

    private static final Logger log = LoggerFactory.getLogger(DuplicatService.class);

    /** Câte cereri trimitem cel mult la ML (limita serviciului este 500). */
    static final int MAX_CERERI_DETECTIE = 200;
    /** Doar cererile din ultimele 48 de ore pot fi duplicate ale unei cereri noi. */
    static final Duration FEREASTRA_DETECTIE = Duration.ofHours(48);

    private final GrupDuplicatRepository grupuri;
    private final CerereAjutorRepository cereri;
    private final DuplicatRespinsRepository respinse;
    private final MlClient mlClient;
    private final EntityManager entityManager;
    private final PrioritateService prioritate;
    private final AuditService audit;
    private final Clock clock;
    /**
     * Tranzacții NOI (REQUIRES_NEW): detectarea rulează după commit-ul cererii, când resursele
     * tranzacției vechi sunt încă legate de fir; cu REQUIRED ne-am „alătura” unei tranzacții încheiate.
     */
    private final TransactionTemplate citireNoua;
    private final TransactionTemplate scriereNoua;
    private final ScopingJudetService scoping;

    @Autowired
    public DuplicatService(GrupDuplicatRepository grupuri, CerereAjutorRepository cereri,
                           DuplicatRespinsRepository respinse, MlClient mlClient, EntityManager entityManager,
                           PrioritateService prioritate, AuditService audit,
                           PlatformTransactionManager transactionManager, Clock clock,
                           ScopingJudetService scoping) {
        this.grupuri = grupuri;
        this.cereri = cereri;
        this.respinse = respinse;
        this.mlClient = mlClient;
        this.entityManager = entityManager;
        this.prioritate = prioritate;
        this.audit = audit;
        this.clock = clock;
        this.scoping = scoping;
        this.citireNoua = new TransactionTemplate(transactionManager);
        this.citireNoua.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.citireNoua.setReadOnly(true);
        this.scriereNoua = new TransactionTemplate(transactionManager);
        this.scriereNoua.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    DuplicatService(GrupDuplicatRepository grupuri, CerereAjutorRepository cereri,
                    DuplicatRespinsRepository respinse, MlClient mlClient, EntityManager entityManager,
                    PrioritateService prioritate, AuditService audit,
                    PlatformTransactionManager transactionManager, Clock clock) {
        this(grupuri, cereri, respinse, mlClient, entityManager, prioritate, audit, transactionManager, clock, null);
    }

    /**
     * Trimite la ML cele mai recente (max. 200) cereri NOUA din județ din ultimele 48 de ore și
     * creează GrupDuplicat pentru grupurile detectate (SPEC 8.5). Trei pași: citire (tranzacție scurtă),
     * apel ML (fără tranzacție), scriere (tranzacție scurtă, cu starea recitită din bază).
     */
    public void detecteazaPentruJudet(Long judetId) {
        List<Map<String, Object>> payload = citireNoua.execute(status -> construiestePayload(judetId));
        if (payload == null || payload.size() < 2) {
            return;
        }
        List<GrupDuplicatMlDto> detectate = mlClient.detecteazaDuplicate(payload);
        if (detectate.isEmpty()) {
            return;
        }
        log.debug("Serviciul ML a propus {} grupuri de duplicate în județul {}.", detectate.size(), judetId);
        scriereNoua.executeWithoutResult(status -> salveazaGrupuri(detectate));
    }

    private List<Map<String, Object>> construiestePayload(Long judetId) {
        LocalDateTime deLa = LocalDateTime.now(clock).minus(FEREASTRA_DETECTIE);
        Specification<CerereAjutor> recenteNoi = (c, q, cb) -> cb.and(
                cb.equal(c.get("judet").get("id"), judetId),
                cb.equal(c.get("status"), StatusCerere.NOUA),
                cb.greaterThanOrEqualTo(c.<LocalDateTime>get("dataCreare"), deLa));
        PageRequest celeMaiNoi = PageRequest.of(0, MAX_CERERI_DETECTIE,
                Sort.by(Sort.Order.desc("dataCreare"), Sort.Order.desc("id")));
        return cereri.findAll(recenteNoi, celeMaiNoi).getContent().stream().map(c -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", c.getId());
            item.put("latitudine", c.getLatitudine());
            item.put("longitudine", c.getLongitudine());
            item.put("dataCreare", c.getDataCreare().toString());
            item.put("descriere", c.getDescriere());
            return item;
        }).toList();
    }

    /** Rulează în tranzacția de scriere: cererile se recitesc, deci statusul și grupul sunt actuale. */
    private void salveazaGrupuri(List<GrupDuplicatMlDto> detectate) {
        Set<Long> toateIds = detectate.stream()
                .flatMap(g -> g.getCereriIds().stream())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (toateIds.isEmpty()) {
            return;
        }
        Map<Long, CerereAjutor> dupaId = new HashMap<>();
        cereri.findAllById(toateIds).forEach(c -> dupaId.put(c.getId(), c));
        Set<String> perechiRespinse = respinse.findIntre(toateIds).stream()
                .map(DuplicatRespins::cheie)
                .collect(Collectors.toSet());

        for (GrupDuplicatMlDto gMl : detectate) {
            List<CerereAjutor> candidate = gMl.getCereriIds().stream()
                    .distinct()
                    .map(dupaId::get)
                    .filter(c -> c != null && c.getStatus() == StatusCerere.NOUA)
                    .toList();
            if (candidate.size() < 2) {
                continue;
            }
            // Dacă există deja un grup nerezolvat pe una dintre cereri, atașăm doar cererile noi negrupate.
            GrupDuplicat existent = candidate.stream()
                    .map(CerereAjutor::getGrupDuplicat)
                    .filter(g -> g != null && !g.esteRezolvat())
                    .findFirst()
                    .orElse(null);

            List<CerereAjutor> membri = new ArrayList<>(existent == null ? List.of() : existent.getCereri());
            List<CerereAjutor> deAdaugat = new ArrayList<>();
            for (CerereAjutor c : candidate) {
                if (c.getGrupDuplicat() == null && compatibila(c, membri, perechiRespinse)) {
                    membri.add(c);
                    deAdaugat.add(c);
                }
            }

            if (existent != null) {
                deAdaugat.forEach(existent::adaugaCerere);
            } else if (deAdaugat.size() >= 2) {
                GrupDuplicat nou = new GrupDuplicat();
                deAdaugat.forEach(nou::adaugaCerere);
                grupuri.save(nou);
            }
        }
    }

    /**
     * O cerere intră în grup doar dacă nu formează o pereche respinsă cu niciun membru existent.
     * Astfel un grup complet respins nu se mai propune, iar dintr-un grup mixt dispar doar perechile respinse.
     */
    static boolean compatibila(CerereAjutor cerere, List<CerereAjutor> membri, Set<String> perechiRespinse) {
        return membri.stream().noneMatch(m -> perechiRespinse.contains(DuplicatRespins.cheie(m.getId(), cerere.getId())));
    }

    @Transactional(readOnly = true)
    public List<GrupDuplicatDto> nerezolvate() {
        LocalDateTime acum = LocalDateTime.now(clock);
        Set<String> permise = scoping == null ? null : scoping.judetePermise();
        if (permise != null && permise.isEmpty()) {
            return List.of();
        }
        return grupuri.findNerezolvate().stream()
                .filter(g -> g.getCereri().stream()
                        .allMatch(c -> ScopingJudetService.permiteCod(permise, c.getJudet().getCod())))
                .map(g -> construiesteDtoCuIndicii(g, acum))
                .toList();
    }

    private GrupDuplicatDto construiesteDtoCuIndicii(GrupDuplicat g, LocalDateTime acum) {
        List<CerereAjutor> lista = g.getCereri();
        List<CerereCoadaDto> dtos = lista.stream()
                .map(c -> CerereCoadaDto.din(c, prioritate.scor(c, acum), prioritate.minuteAsteptare(c, acum)))
                .toList();

        double distMaxKm = 0.0;
        long difMaxMin = 0L;
        for (int i = 0; i < lista.size(); i++) {
            for (int j = i + 1; j < lista.size(); j++) {
                CerereAjutor a = lista.get(i);
                CerereAjutor b = lista.get(j);
                double km = GeoUtil.distantaKm(a.getLatitudine(), a.getLongitudine(),
                        b.getLatitudine(), b.getLongitudine());
                distMaxKm = Math.max(distMaxKm, km);
                long min = Math.abs(Duration.between(a.getDataCreare(), b.getDataCreare()).toMinutes());
                difMaxMin = Math.max(difMaxMin, min);
            }
        }
        int distMetri = (int) Math.round(distMaxKm * 1000.0);
        List<String> cuvinteComune = extrageCuvinteComune(lista);
        String explicatie = "Apropiere " + distMetri + " m, diferență de timp " + difMaxMin + " min"
                + (cuvinteComune.isEmpty() ? "." : ", cuvinte comune: " + String.join(", ", cuvinteComune) + ".");
        return new GrupDuplicatDto(g.getId(), g.getDataCreare(), dtos, distMetri, difMaxMin, cuvinteComune, explicatie);
    }

    private static List<String> extrageCuvinteComune(List<CerereAjutor> lista) {
        if (lista.size() < 2) {
            return List.of();
        }
        Set<String> stop = Set.of("este", "sunt", "avem", "pentru", "care", "fara", "nevoie", "ajutor", "zona", "strada");
        Map<String, Integer> frecventa = new LinkedHashMap<>();
        for (CerereAjutor c : lista) {
            String norm = DetectorPromptInjection.faraDiacritice(c.getDescriere() + " " + c.getAdresa());
            Set<String> uniceCerere = new LinkedHashSet<>();
            for (String p : norm.split("[^a-z0-9]+")) {
                if (p.length() >= 4 && !stop.contains(p)) {
                    uniceCerere.add(p);
                }
            }
            for (String cuv : uniceCerere) {
                frecventa.merge(cuv, 1, Integer::sum);
            }
        }
        return frecventa.entrySet().stream()
                .filter(e -> e.getValue() >= 2)
                .map(Map.Entry::getKey)
                .limit(6)
                .toList();
    }

    @Transactional
    public void rezolva(Long grupId, DuplicatRequest decizie) {
        GrupDuplicat grup = grupuri.findById(grupId)
                .orElseThrow(() -> new ResursaInexistentaException("Grup de duplicate", grupId));
        if (scoping != null) {
            grup.getCereri().forEach(c -> scoping.verificaAccesJudet(c.getJudet().getCod()));
        }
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

    /** Grupul se desface, iar fiecare pereche din el se ține minte ca „nu sunt duplicate”. */
    private void respinge(GrupDuplicat grup) {
        List<Long> ids = grup.getCereri().stream().map(CerereAjutor::getId).sorted().toList();
        inregistreazaPerechiRespinse(ids);
        grup.elibereazaCereri();
        grupuri.delete(grup);
        audit.inregistreaza(TipActiune.UNIRE_DUPLICATE, "GrupDuplicat", grup.getId(),
                detalii("rezultat", "RESPINSA", "cereri", ids));
    }

    private void inregistreazaPerechiRespinse(List<Long> ids) {
        if (ids.size() < 2) {
            return;
        }
        Set<String> existente = respinse.findIntre(ids).stream()
                .map(DuplicatRespins::cheie)
                .collect(Collectors.toSet());
        LocalDateTime acum = LocalDateTime.now(clock);
        List<DuplicatRespins> noi = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            for (int j = i + 1; j < ids.size(); j++) {
                if (!existente.contains(DuplicatRespins.cheie(ids.get(i), ids.get(j)))) {
                    noi.add(new DuplicatRespins(ids.get(i), ids.get(j), acum));
                }
            }
        }
        if (!noi.isEmpty()) {
            respinse.saveAll(noi);
        }
    }

    /** Cererea aleasă rămâne în coadă; celelalte devin DUPLICAT. */
    private void uneste(GrupDuplicat grup, Long reprezentativaId) {
        CerereAjutor reprezentativa = grup.getCereri().stream()
                .filter(c -> c.getId().equals(reprezentativaId))
                .findFirst()
                .orElseThrow(() -> new TranzitieInvalidaException("Cererea aleasă nu face parte din acest grup."));
        if (grup.getCereri().stream().anyMatch(c -> !c.getStatus().poateTreceIn(StatusCerere.DUPLICAT))) {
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
