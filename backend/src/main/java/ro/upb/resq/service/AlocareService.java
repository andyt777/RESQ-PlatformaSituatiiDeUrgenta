package ro.upb.resq.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.StocInsuficientException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.exception.VoluntarIndisponibilException;
import ro.upb.resq.model.dto.MisiuneDto;
import ro.upb.resq.model.dto.PropunereAlocareDto;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.ResursaCeruta;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Alocarea unei cereri (SPEC 6.5): propune cel mai apropiat adăpost cu stoc suficient și
 * un voluntar potrivit; la confirmare scade stocurile și creează misiunea, într-o singură tranzacție.
 */
@Service
public class AlocareService {

    private final CerereAjutorRepository cereri;
    private final AdapostRepository adaposturi;
    private final StocRepository stocuri;
    private final VoluntarRepository voluntari;
    private final MisiuneRepository misiuni;
    private final StocService stocService;
    private final AuditService audit;
    private final UtilizatorCurent utilizatorCurent;
    private final ScopingJudetService scoping;

    @Autowired
    public AlocareService(CerereAjutorRepository cereri, AdapostRepository adaposturi, StocRepository stocuri,
                          VoluntarRepository voluntari, MisiuneRepository misiuni, StocService stocService,
                          AuditService audit, UtilizatorCurent utilizatorCurent, ScopingJudetService scoping) {
        this.cereri = cereri;
        this.adaposturi = adaposturi;
        this.stocuri = stocuri;
        this.voluntari = voluntari;
        this.misiuni = misiuni;
        this.stocService = stocService;
        this.audit = audit;
        this.utilizatorCurent = utilizatorCurent;
        this.scoping = scoping;
    }

    AlocareService(CerereAjutorRepository cereri, AdapostRepository adaposturi, StocRepository stocuri,
                   VoluntarRepository voluntari, MisiuneRepository misiuni, StocService stocService,
                   AuditService audit, UtilizatorCurent utilizatorCurent) {
        this(cereri, adaposturi, stocuri, voluntari, misiuni, stocService, audit, utilizatorCurent, null);
    }

    // ---------------------------------------------------------------- propunere

    /** Pașii 1–5 din 6.5. Nu salvează nimic. */
    @Transactional(readOnly = true)
    public PropunereAlocareDto propune(Long cerereId) {
        CerereAjutor cerere = cereri.findById(cerereId)
                .orElseThrow(() -> new ResursaInexistentaException("Cerere", cerereId));
        if (scoping != null) {
            scoping.verificaAccesJudet(cerere.getJudet().getCod());
        }
        verificaNoua(cerere);
        return calculeazaPropunerea(cerere);
    }

    private PropunereAlocareDto calculeazaPropunerea(CerereAjutor cerere) {
        Adapost adapost = celMaiApropiatAdapost(cerere);
        Voluntar voluntar = celMaiPotrivitVoluntar(cerere);
        return PropunereAlocareDto.din(cerere.getId(), adapost, distantaKm(cerere, adapost), voluntar);
    }

    /** Pașii 2–3: adăposturile din județ cu stoc suficient pentru TOATE resursele cerute; cel mai apropiat. */
    Adapost celMaiApropiatAdapost(CerereAjutor cerere) {
        Long judetId = cerere.getJudet().getId();
        if (adaposturi.findByJudetId(judetId).isEmpty()) {
            throw new StocInsuficientException("Județul " + cerere.getJudet().getNume() + " nu are niciun adăpost înregistrat.");
        }
        verificaResurseleNuAuExpirat(cerere);

        // HashMap: adăpost → (resursă → stoc), construit dintr-o singură interogare.
        Map<Long, Map<Long, Stoc>> stocuriPeAdapost = new HashMap<>();
        Map<Long, Adapost> adaposturiDupaId = new HashMap<>();
        for (Stoc stoc : stocuri.findDinJudet(judetId)) {
            stocuriPeAdapost.computeIfAbsent(stoc.getAdapost().getId(), id -> new HashMap<>())
                    .put(stoc.getResursa().getId(), stoc);
            adaposturiDupaId.putIfAbsent(stoc.getAdapost().getId(), stoc.getAdapost());
        }

        return stocuriPeAdapost.entrySet().stream()
                .filter(intrare -> acoperaToateResursele(intrare.getValue(), cerere.getResurseCerute()))
                .map(intrare -> adaposturiDupaId.get(intrare.getKey()))
                .min(Comparator.comparingDouble(adapost -> distantaKm(cerere, adapost)))
                .orElseThrow(() -> new StocInsuficientException("Niciun adăpost din județul "
                        + cerere.getJudet().getNume() + " nu are stoc suficient pentru această cerere."));
    }

    /** Pasul 4: voluntar disponibil din județ; cu PRIM_AJUTOR dacă sunt răniți; cel mai puțin încărcat. */
    Voluntar celMaiPotrivitVoluntar(CerereAjutor cerere) {
        return voluntari.findByJudetIdAndDisponibilTrue(cerere.getJudet().getId()).stream()
                .filter(v -> esteVoluntarPotrivit(v, cerere))
                .min(Comparator.comparingLong(Voluntar::numarMisiuniActive).thenComparing(Voluntar::getId))
                .orElseThrow(() -> new VoluntarIndisponibilException(cerere.isAreRaniti()
                        ? "Niciun voluntar disponibil cu prim ajutor în județul " + cerere.getJudet().getNume() + "."
                        : "Niciun voluntar disponibil în județul " + cerere.getJudet().getNume() + "."));
    }

    private static boolean esteVoluntarPotrivit(Voluntar voluntar, CerereAjutor cerere) {
        return voluntar.poateFiAlocat()
                && (!cerere.isAreRaniti() || voluntar.areAbilitatea(Abilitate.PRIM_AJUTOR));
    }

    private static boolean acoperaToateResursele(Map<Long, Stoc> stocuriAdapost, List<ResursaCeruta> cerute) {
        for (ResursaCeruta rc : cerute) {
            Stoc stoc = stocuriAdapost.get(rc.getResursa().getId());
            if (stoc == null || !stoc.acopera(rc.getCantitate())) {
                return false;
            }
        }
        return true;
    }

    /** Polimorfism prin interfața Alocabil: un aliment sau medicament expirat nu se distribuie. */
    private static void verificaResurseleNuAuExpirat(CerereAjutor cerere) {
        for (ResursaCeruta rc : cerere.getResurseCerute()) {
            if (!rc.getResursa().poateFiAlocat()) {
                throw new StocInsuficientException("Resursa „" + rc.getResursa().getNume() + "” a expirat și nu poate fi distribuită.");
            }
        }
    }

    // ---------------------------------------------------------------- confirmare

    /**
     * Confirmă alocarea (propusă sau modificată de coordonator), totul într-o tranzacție:
     * scade stocurile cu mișcări IESIRE, creează misiunea ACTIVA, voluntarul devine indisponibil,
     * cererea devine ALOCATA, se verifică pragurile. Orice eroare anulează tot.
     */
    @Transactional
    public MisiuneDto confirma(Long cerereId, Long adapostId, Long voluntarId) {
        // 1. ÎNTÂI blocările, mereu în aceeași ordine (cerere → voluntar → stocuri după id), ca să nu apară deadlock.
        //    Ordinea contează și pentru prospețimea datelor: Hibernate nu reîncarcă un obiect deja aflat în
        //    sesiune, deci un rând citit înainte de FOR UPDATE ar rămâne cu valorile vechi din memorie.
        CerereAjutor cerere = cereri.findByIdPentruActualizare(cerereId)
                .orElseThrow(() -> new ResursaInexistentaException("Cerere", cerereId));
        if (scoping != null) {
            scoping.verificaAccesJudet(cerere.getJudet().getCod());
        }
        verificaNoua(cerere);
        Adapost adapost = adaposturi.findById(adapostId)
                .orElseThrow(() -> new ResursaInexistentaException("Adăpost", adapostId));
        if (!adapost.getJudet().getId().equals(cerere.getJudet().getId())) {
            throw new StocInsuficientException("Adăpostul ales nu este în județul cererii.");
        }
        Voluntar voluntar = voluntari.findByIdPentruActualizare(voluntarId)
                .orElseThrow(() -> new ResursaInexistentaException("Voluntar", voluntarId));
        Map<Long, Stoc> stocuriBlocate = blocheazaStocurile(cerere, adapost);

        // 2. Abia acum propunerea: vede rândurile blocate, cu valorile proaspete.
        Optional<PropunereAlocareDto> propunere = propunereDacaExista(cerere);

        // 3. Validare și modificare.
        valideazaVoluntarul(cerere, voluntar);
        verificaResurseleNuAuExpirat(cerere);
        Utilizator coordonator = utilizatorCurent.obtine();
        List<Map<String, Object>> stocuriModificate = scadeStocurile(cerere, stocuriBlocate, coordonator);

        Misiune misiune = misiuni.save(new Misiune(voluntar, cerere, adapost));
        voluntar.setDisponibil(false);
        cerere.setStatus(StatusCerere.ALOCATA);

        boolean modificata = propunere
                .map(p -> !p.getAdapostId().equals(adapostId) || !p.getVoluntarId().equals(voluntarId))
                .orElse(true);
        audit.inregistreaza(modificata ? TipActiune.MODIFICARE_ALOCARE : TipActiune.CONFIRMARE_ALOCARE,
                "CerereAjutor", cerere.getId(), detalii(
                        "misiuneId", misiune.getId(), "adapostId", adapostId, "voluntarId", voluntarId,
                        "propunereAdapostId", propunere.map(PropunereAlocareDto::getAdapostId).orElse(null),
                        "propunereVoluntarId", propunere.map(PropunereAlocareDto::getVoluntarId).orElse(null),
                        "stocuri", stocuriModificate));
        return MisiuneDto.din(misiune, MisiuneService.MAXIM_INCERCARI_CONFIRMARE);
    }

    /** Propunerea sistemului, ca să știm dacă coordonatorul a confirmat-o sau a modificat-o. */
    private Optional<PropunereAlocareDto> propunereDacaExista(CerereAjutor cerere) {
        try {
            return Optional.of(calculeazaPropunerea(cerere));
        } catch (StocInsuficientException | VoluntarIndisponibilException faraPropunere) {
            return Optional.empty();
        }
    }

    private static void valideazaVoluntarul(CerereAjutor cerere, Voluntar voluntar) {
        if (!voluntar.getJudet().getId().equals(cerere.getJudet().getId())) {
            throw new VoluntarIndisponibilException("Voluntarul ales nu este din județul cererii.");
        }
        if (!esteVoluntarPotrivit(voluntar, cerere)) {
            throw new VoluntarIndisponibilException(voluntar.isDisponibil()
                    ? "Cererea are răniți: voluntarul trebuie să aibă abilitatea PRIM_AJUTOR."
                    : "Voluntarul ales nu este disponibil.");
        }
    }

    /** Blochează stocurile cerute din adăpost (în ordinea id-ului); cheia este id-ul resursei. */
    private Map<Long, Stoc> blocheazaStocurile(CerereAjutor cerere, Adapost adapost) {
        List<Long> resursaIds = cerere.getResurseCerute().stream().map(rc -> rc.getResursa().getId()).toList();
        Map<Long, Stoc> blocate = new HashMap<>();
        stocuri.findPentruActualizare(adapost.getId(), resursaIds)
                .forEach(stoc -> blocate.put(stoc.getResursa().getId(), stoc));
        return blocate;
    }

    /** Scade stocurile deja blocate; întoarce valorile înainte/după, pentru audit. */
    private List<Map<String, Object>> scadeStocurile(CerereAjutor cerere, Map<Long, Stoc> blocate,
                                                     Utilizator coordonator) {
        List<Map<String, Object>> modificari = new ArrayList<>();
        for (ResursaCeruta rc : cerere.getResurseCerute()) {
            Stoc stoc = blocate.get(rc.getResursa().getId());
            if (stoc == null) {
                throw new StocInsuficientException("Adăpostul ales nu are stoc de „" + rc.getResursa().getNume() + "”.");
            }
            int inainte = stoc.getCantitate();
            stocService.aplica(stoc, TipMiscare.IESIRE, rc.getCantitate(), coordonator); // aruncă dacă nu ajunge
            modificari.add(detalii("stocId", stoc.getId(), "resursa", rc.getResursa().getNume(),
                    "inainte", inainte, "dupa", stoc.getCantitate()));
        }
        return modificari;
    }

    // ---------------------------------------------------------------- utilitare

    private static void verificaNoua(CerereAjutor cerere) {
        if (!cerere.getStatus().poateTreceIn(StatusCerere.ALOCATA)) {
            throw new TranzitieInvalidaException("Doar cererile NOUA pot fi alocate (cererea este "
                    + cerere.getStatus() + ").");
        }
    }

    private static double distantaKm(CerereAjutor cerere, Adapost adapost) {
        return GeoUtil.distantaKm(cerere.getLatitudine(), cerere.getLongitudine(),
                adapost.getLatitudine(), adapost.getLongitudine());
    }
}
