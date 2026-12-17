package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.event.NotificareSistemEvent;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.StocInsuficientException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.exception.VoluntarIndisponibilException;
import ro.upb.resq.model.dto.MisiuneDto;
import ro.upb.resq.model.dto.PropunereAlocareDto;
import ro.upb.resq.model.dto.ResursaCerutaDto;
import ro.upb.resq.model.dto.RidicareMisiuneDto;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.ResursaCeruta;
import ro.upb.resq.model.entity.RidicareMisiune;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.model.enums.TipIncident;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;
import ro.upb.resq.service.strategie.RegistruStrategiiAlocare;
import ro.upb.resq.service.strategie.StrategieAlocare;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Alocarea unei cereri (SPEC 6.5 + IMPLEMENTARE.md — Etapa 3):
 * - Strategy ({@link StrategieAlocare}) per tip de incident;
 * - Dijkstra ({@link RuteService}) pe graful de drumuri cu ocolirea {@code DRUM_BLOCAT};
 * - Plan B la lipsă de stoc: (1) județe vecine, (2) împărțire greedy între cel mult 2 adăposturi;
 * - Motive explicite pentru alegerea adăpostului (sau adăposturilor) și a voluntarului.
 */
@Service
public class AlocareService {

    public static final String PLAN_B_NICIUNUL = "NICIUNUL";
    public static final String PLAN_B_JUDET_VECIN = "JUDET_VECIN";
    public static final String PLAN_B_IMPARTIT = "IMPARTIT_DOUA_ADAPOSTURI";

    private final CerereAjutorRepository cereri;
    private final AdapostRepository adaposturi;
    private final StocRepository stocuri;
    private final VoluntarRepository voluntari;
    private final MisiuneRepository misiuni;
    private final StocService stocService;
    private final AuditService audit;
    private final UtilizatorCurent utilizatorCurent;
    private final ScopingJudetService scoping;
    private final JudetRepository judete;
    private final RegistruStrategiiAlocare strategii;
    private final RuteService rute;
    private final EvenimenteSseService sse;
    private final TuraEfortService turaEfort;
    private final ApplicationEventPublisher evenimente;

    @Autowired
    public AlocareService(CerereAjutorRepository cereri, AdapostRepository adaposturi, StocRepository stocuri,
                          VoluntarRepository voluntari, MisiuneRepository misiuni, StocService stocService,
                          AuditService audit, UtilizatorCurent utilizatorCurent, ScopingJudetService scoping,
                          JudetRepository judete, RegistruStrategiiAlocare strategii, RuteService rute,
                          EvenimenteSseService sse,
                          @Autowired(required = false) TuraEfortService turaEfort,
                          @Autowired(required = false) ApplicationEventPublisher evenimente) {
        this.cereri = cereri;
        this.adaposturi = adaposturi;
        this.stocuri = stocuri;
        this.voluntari = voluntari;
        this.misiuni = misiuni;
        this.stocService = stocService;
        this.audit = audit;
        this.utilizatorCurent = utilizatorCurent;
        this.scoping = scoping;
        this.judete = judete;
        this.strategii = strategii == null ? new RegistruStrategiiAlocare() : strategii;
        this.rute = rute;
        this.sse = sse;
        this.turaEfort = turaEfort;
        this.evenimente = evenimente;
    }

    AlocareService(CerereAjutorRepository cereri, AdapostRepository adaposturi, StocRepository stocuri,
                   VoluntarRepository voluntari, MisiuneRepository misiuni, StocService stocService,
                   AuditService audit, UtilizatorCurent utilizatorCurent) {
        this(cereri, adaposturi, stocuri, voluntari, misiuni, stocService, audit, utilizatorCurent,
                null, null, new RegistruStrategiiAlocare(), null, null, null, null);
    }

    // ---------------------------------------------------------------- propunere

    private record CandidatAdapost(
            Adapost adapost,
            RuteService.RezultatRuta ruta,
            Map<Long, Stoc> stocuriPeResursa,
            boolean dinJudetVecin
    ) {
    }

    private record PlanRidicari(
            String planB,
            CandidatAdapost principal,
            CandidatAdapost secundar,
            Map<Long, Integer> cantitatiPrincipal,
            Map<Long, Integer> cantitatiSecundar
    ) {
    }

    /** Pașii 1–5 din SPEC 6.5 + Plan B + explicații (Etapa 3). Nu salvează nimic. */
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
        StrategieAlocare strategie = strategii.pentru(cerere);
        PlanRidicari plan = alegePlanRidicari(cerere);
        Voluntar voluntar = celMaiPotrivitVoluntar(cerere, strategie, plan.principal().adapost().getJudet());

        PropunereAlocareDto dto = PropunereAlocareDto.din(
                cerere.getId(), plan.principal().adapost(), plan.principal().ruta().distantaKm(), voluntar);
        dto.setStrategie(strategie.nume());
        dto.setPlanB(plan.planB());
        dto.setOcolireDrumBlocat(plan.principal().ruta().ocolireDrumBlocat()
                || (plan.secundar() != null && plan.secundar().ruta().ocolireDrumBlocat()));
        dto.setTraseuDrum(plan.principal().ruta().traseuLocalitati());
        dto.setRidicari(construiesteRidicariDto(cerere, plan));
        dto.setMotive(construiesteMotive(cerere, strategie, plan, voluntar));
        return dto;
    }

    private PlanRidicari alegePlanRidicari(CerereAjutor cerere) {
        Long judetId = cerere.getJudet().getId();
        List<Adapost> dinJudet = adaposturi.findByJudetId(judetId);
        List<Judet> vecini = judete == null ? List.of() : judete.findVecini(judetId);
        if (dinJudet.isEmpty() && vecini.isEmpty()) {
            throw new StocInsuficientException("Județul " + cerere.getJudet().getNume() + " nu are niciun adăpost înregistrat.");
        }
        verificaResurseleNuAuExpirat(cerere);

        List<CandidatAdapost> candidatiJudet = construiesteCandidati(cerere, judetId, false);
        Map<Long, Integer> cerute = hartaCerute(cerere);

        // 1. Cazul standard: cel mai apropiat adăpost din același județ cu stoc complet.
        Optional<CandidatAdapost> completJudet = candidatiJudet.stream()
                .filter(c -> acoperaToateResursele(c.stocuriPeResursa(), cerere.getResurseCerute()))
                .findFirst();
        if (completJudet.isPresent()) {
            return new PlanRidicari(PLAN_B_NICIUNUL, completJudet.get(), null, cerute, Map.of());
        }

        // 2. Plan B (partea 1): căutare în județele vecine (stoc complet într-un singur adăpost).
        List<CandidatAdapost> candidatiVecini = new ArrayList<>();
        for (Judet vecin : vecini) {
            candidatiVecini.addAll(construiesteCandidati(cerere, vecin.getId(), true));
        }
        candidatiVecini.sort(Comparator.comparingDouble(c -> c.ruta().distantaKm()));

        Optional<CandidatAdapost> completVecin = candidatiVecini.stream()
                .filter(c -> acoperaToateResursele(c.stocuriPeResursa(), cerere.getResurseCerute()))
                .findFirst();
        if (completVecin.isPresent()) {
            return new PlanRidicari(PLAN_B_JUDET_VECIN, completVecin.get(), null, cerute, Map.of());
        }

        // 3. Plan B (partea 2): algoritm greedy de împărțire între cel mult două adăposturi.
        List<CandidatAdapost> toti = new ArrayList<>(candidatiJudet.size() + candidatiVecini.size());
        toti.addAll(candidatiJudet);
        toti.addAll(candidatiVecini);
        toti.sort(Comparator.comparingDouble(c -> c.ruta().distantaKm()));

        Optional<PlanRidicari> impartit = imparteGreedyPeDouaAdaposturi(cerere, toti);
        if (impartit.isPresent()) {
            return impartit.get();
        }

        if (dinJudet.isEmpty()) {
            throw new StocInsuficientException("Județul " + cerere.getJudet().getNume()
                    + " nu are niciun adăpost cu stoc disponibil.");
        }
        throw new StocInsuficientException("Niciun adăpost (și nicio combinație de 2 adăposturi din județul "
                + cerere.getJudet().getNume() + " sau județele vecine) nu are stoc suficient pentru această cerere.");
    }

    /**
     * Algoritm greedy pe cel mult 2 adăposturi (IMPLEMENTARE.md — Etapa 3):
     * cel mai apropiat adăpost (care are cel puțin o resursă utilă) ia tot ce poate,
     * iar al doilea cel mai apropiat adăpost care acoperă restul completează cererea.
     */
    static Optional<PlanRidicari> imparteGreedyPeDouaAdaposturi(CerereAjutor cerere, List<CandidatAdapost> candidatiOrdonati) {
        Map<Long, Integer> cerute = hartaCerute(cerere);
        for (int i = 0; i < candidatiOrdonati.size(); i++) {
            CandidatAdapost primul = candidatiOrdonati.get(i);
            Map<Long, Integer> luatPrimul = new LinkedHashMap<>();
            Map<Long, Integer> ramas = new LinkedHashMap<>();
            int totalLuatPrimul = 0;

            for (Map.Entry<Long, Integer> intrare : cerute.entrySet()) {
                Long resId = intrare.getKey();
                int necesar = intrare.getValue();
                Stoc s = primul.stocuriPeResursa().get(resId);
                int disponibil = s == null ? 0 : Math.max(0, s.getCantitate());
                int luat = Math.min(necesar, disponibil);
                if (luat > 0) {
                    luatPrimul.put(resId, luat);
                    totalLuatPrimul += luat;
                }
                if (necesar - luat > 0) {
                    ramas.put(resId, necesar - luat);
                }
            }
            if (totalLuatPrimul == 0 || ramas.isEmpty()) {
                continue;
            }

            for (int j = 0; j < candidatiOrdonati.size(); j++) {
                if (i == j) {
                    continue;
                }
                CandidatAdapost doilea = candidatiOrdonati.get(j);
                if (acoperaHarta(doilea.stocuriPeResursa(), ramas)) {
                    return Optional.of(new PlanRidicari(PLAN_B_IMPARTIT, primul, doilea, luatPrimul, ramas));
                }
            }
        }
        return Optional.empty();
    }

    private List<CandidatAdapost> construiesteCandidati(CerereAjutor cerere, Long judetId, boolean dinVecin) {
        Map<Long, Map<Long, Stoc>> stocuriPeAdapost = new HashMap<>();
        Map<Long, Adapost> adaposturiDupaId = new HashMap<>();
        for (Stoc stoc : stocuri.findDinJudet(judetId)) {
            stocuriPeAdapost.computeIfAbsent(stoc.getAdapost().getId(), id -> new HashMap<>())
                    .put(stoc.getResursa().getId(), stoc);
            adaposturiDupaId.putIfAbsent(stoc.getAdapost().getId(), stoc.getAdapost());
        }
        Long incidentId = cerere.getIncident() == null ? null : cerere.getIncident().getId();
        List<CandidatAdapost> lista = new ArrayList<>();
        for (Map.Entry<Long, Map<Long, Stoc>> intrare : stocuriPeAdapost.entrySet()) {
            Adapost adapost = adaposturiDupaId.get(intrare.getKey());
            RuteService.RezultatRuta ruta = calculeazaRuta(cerere, adapost, incidentId);
            lista.add(new CandidatAdapost(adapost, ruta, intrare.getValue(), dinVecin));
        }
        lista.sort(Comparator.comparingDouble(c -> c.ruta().distantaKm()));
        return lista;
    }

    /** Compatibilitate cu testele unitare existente: cel mai apropiat adăpost din județ cu stoc complet. */
    Adapost celMaiApropiatAdapost(CerereAjutor cerere) {
        return alegePlanRidicari(cerere).principal().adapost();
    }

    /** Compatibilitate cu testele unitare existente. */
    Voluntar celMaiPotrivitVoluntar(CerereAjutor cerere) {
        return celMaiPotrivitVoluntar(cerere, strategii.pentru(cerere), cerere.getJudet());
    }

    /**
     * Pasul 4 + Strategy (Etapa 3): voluntar disponibil; prioritizează abilitatea recomandată de strategie
     * (ex. MEDIC la cutremur cu răniți, BARCA la inundație cu evacuare), respectă regula PRIM_AJUTOR la răniți,
     * și alege voluntarul cel mai puțin încărcat. Dacă în județul cererii nu e nimeni, dar adăpostul propus e
     * dintr-un județ vecin, caută și în județul vecin.
     */
    Voluntar celMaiPotrivitVoluntar(CerereAjutor cerere, StrategieAlocare strategie, Judet judetAdapost) {
        Optional<Abilitate> preferata = strategie.abilitatePreferata(cerere);
        List<Voluntar> candidati = new ArrayList<>(voluntari.findByJudetIdAndDisponibilTrue(cerere.getJudet().getId()));
        if (candidati.stream().noneMatch(v -> esteVoluntarPotrivit(v, cerere))
                && judetAdapost != null && !judetAdapost.getId().equals(cerere.getJudet().getId())) {
            candidati.addAll(voluntari.findByJudetIdAndDisponibilTrue(judetAdapost.getId()));
        }

        Comparator<Voluntar> ordine = Comparator
                .comparing((Voluntar v) -> !(preferata.isPresent() && v.areAbilitatea(preferata.get())))
                .thenComparingLong(Voluntar::numarMisiuniActive)
                .thenComparing(Voluntar::getId);

        return candidati.stream()
                .filter(v -> esteVoluntarPotrivit(v, cerere))
                .filter(v -> turaEfort == null || !turaEfort.estePestePrag(v.getId()))
                .min(ordine)
                .orElseThrow(() -> new VoluntarIndisponibilException(cerere.isAreRaniti()
                        ? "Niciun voluntar disponibil (sub pragul de efort) cu prim ajutor sau medic în județul " + cerere.getJudet().getNume() + "."
                        : "Niciun voluntar disponibil (sub pragul de efort) în județul " + cerere.getJudet().getNume() + "."));
    }

    private static boolean esteVoluntarPotrivit(Voluntar voluntar, CerereAjutor cerere) {
        return voluntar.poateFiAlocat()
                && (!cerere.isAreRaniti()
                || voluntar.areAbilitatea(Abilitate.PRIM_AJUTOR)
                || voluntar.areAbilitatea(Abilitate.MEDIC));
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

    private static boolean acoperaHarta(Map<Long, Stoc> stocuriAdapost, Map<Long, Integer> necesar) {
        for (Map.Entry<Long, Integer> e : necesar.entrySet()) {
            Stoc stoc = stocuriAdapost.get(e.getKey());
            if (stoc == null || !stoc.acopera(e.getValue())) {
                return false;
            }
        }
        return true;
    }

    private static Map<Long, Integer> hartaCerute(CerereAjutor cerere) {
        Map<Long, Integer> harta = new LinkedHashMap<>();
        for (ResursaCeruta rc : cerere.getResurseCerute()) {
            harta.merge(rc.getResursa().getId(), rc.getCantitate(), Integer::sum);
        }
        return harta;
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

    @Transactional
    public MisiuneDto confirma(Long cerereId, Long adapostId, Long voluntarId) {
        return confirma(cerereId, adapostId, voluntarId, null);
    }

    /**
     * Confirmă alocarea (1 adăpost sau Plan B cu 2 adăposturi), totul într-o singură tranzacție:
     * blochează cererea → voluntarul → stocurile în ordinea crescătoare a ID-urilor, scade stocurile
     * (cu FEFO pe loturi), creează misiunea ACTIVA cu {@link RidicareMisiune} în ordine, voluntarul
     * devine indisponibil și cererea devine ALOCATA.
     */
    @Transactional
    public MisiuneDto confirma(Long cerereId, Long adapostId, Long voluntarId, Long adapostSecundarId) {
        return confirma(cerereId, adapostId, voluntarId, adapostSecundarId, false, null, null);
    }

    @Transactional
    public MisiuneDto confirma(Long cerereId, Long adapostId, Long voluntarId, Long adapostSecundarId,
                               boolean forteazaPestePrag, String motivFortare, Boolean livrareFaraContact) {
        CerereAjutor cerere = cereri.findByIdPentruActualizare(cerereId)
                .orElseThrow(() -> new ResursaInexistentaException("Cerere", cerereId));
        if (scoping != null) {
            scoping.verificaAccesJudet(cerere.getJudet().getCod());
        }
        verificaNoua(cerere);
        Adapost adapost = adaposturi.findById(adapostId)
                .orElseThrow(() -> new ResursaInexistentaException("Adăpost", adapostId));
        verificaJudetAdapostPermis(cerere, adapost);

        Adapost adapostSecundar = null;
        if (adapostSecundarId != null && !adapostSecundarId.equals(adapostId)) {
            adapostSecundar = adaposturi.findById(adapostSecundarId)
                    .orElseThrow(() -> new ResursaInexistentaException("Adăpost secundar", adapostSecundarId));
            verificaJudetAdapostPermis(cerere, adapostSecundar);
        }

        Voluntar voluntar = voluntari.findByIdPentruActualizare(voluntarId)
                .orElseThrow(() -> new ResursaInexistentaException("Voluntar", voluntarId));

        // Blocăm stocurile în ordinea crescătoare a adapostId pentru a preveni deadlock-urile.
        Map<Long, Stoc> stocuriPrincipal;
        Map<Long, Stoc> stocuriSecundar = Map.of();
        if (adapostSecundar == null) {
            stocuriPrincipal = blocheazaStocurile(cerere, adapost);
        } else if (adapost.getId() < adapostSecundar.getId()) {
            stocuriPrincipal = blocheazaStocurile(cerere, adapost);
            stocuriSecundar = blocheazaStocurile(cerere, adapostSecundar);
        } else {
            stocuriSecundar = blocheazaStocurile(cerere, adapostSecundar);
            stocuriPrincipal = blocheazaStocurile(cerere, adapost);
        }

        Optional<PropunereAlocareDto> propunere = propunereDacaExista(cerere);

        valideazaVoluntarul(cerere, voluntar, adapost, adapostSecundar);
        boolean pragDepasit = turaEfort != null && turaEfort.estePestePrag(voluntar.getId());
        if (pragDepasit) {
            if (!forteazaPestePrag) {
                throw new VoluntarIndisponibilException(turaEfort.motivPragDepasit(voluntar.getId())
                        + " Confirmă forțarea cu un motiv explicit dacă alocarea este neapărat necesară.");
            }
            if (motivFortare == null || motivFortare.isBlank()) {
                throw new ValidationException("Motivul forțării peste pragul de efort al voluntarului este obligatoriu.");
            }
        }
        verificaResurseleNuAuExpirat(cerere);
        Utilizator coordonator = utilizatorCurent.obtine();

        Misiune misiune = new Misiune(voluntar, cerere, adapost);
        boolean faraContact = Boolean.TRUE.equals(livrareFaraContact)
                || (livrareFaraContact == null && cerere.getIncident() != null
                && cerere.getIncident().getTip() == TipIncident.EPIDEMIE);
        misiune.setLivrareFaraContact(faraContact);
        Long incidentId = cerere.getIncident() == null ? null : cerere.getIncident().getId();
        List<Map<String, Object>> stocuriModificate;

        if (adapostSecundar == null) {
            stocuriModificate = scadeStocurile(cerere, stocuriPrincipal, coordonator);
            RidicareMisiune r1 = misiune.adaugaRidicare(adapost, 1,
                    calculeazaRuta(cerere, adapost, incidentId).distantaKm());
            cerere.getResurseCerute().forEach(rc -> r1.adaugaResursa(rc.getResursa(), rc.getCantitate()));
        } else {
            stocuriModificate = scadeStocurileImpartite(
                    cerere, misiune, adapost, stocuriPrincipal, adapostSecundar, stocuriSecundar, coordonator, incidentId);
        }

        misiune = misiuni.save(misiune);
        voluntar.setDisponibil(false);
        cerere.setStatus(StatusCerere.ALOCATA);

        boolean modificata = propunere
                .map(p -> !p.getAdapostId().equals(adapostId) || !p.getVoluntarId().equals(voluntarId))
                .orElse(true);
        audit.inregistreaza(modificata ? TipActiune.MODIFICARE_ALOCARE : TipActiune.CONFIRMARE_ALOCARE,
                "CerereAjutor", cerere.getId(), detalii(
                        "misiuneId", misiune.getId(), "adapostId", adapostId,
                        "adapostSecundarId", adapostSecundar == null ? null : adapostSecundar.getId(),
                        "voluntarId", voluntarId,
                        "propunereAdapostId", propunere.map(PropunereAlocareDto::getAdapostId).orElse(null),
                        "propunereVoluntarId", propunere.map(PropunereAlocareDto::getVoluntarId).orElse(null),
                        "stocuri", stocuriModificate));
        if (pragDepasit) {
            audit.inregistreaza(TipActiune.FORTARE_PRAG_EFORT, "Misiune", misiune.getId(),
                    detalii("voluntarId", voluntarId, "motiv", motivFortare.trim(), "cerereId", cerereId));
        }
        if (evenimente != null) {
            evenimente.publishEvent(new NotificareSistemEvent(
                    voluntar.getUtilizator().getId(),
                    voluntar.getUtilizator().getEmail(),
                    voluntar.getTelefon(),
                    "Misiune nouă ResQ #" + misiune.getId() + " (" + cerere.getCodUrmarire() + ")",
                    "Ridicare: " + adapost.getNume() + " → Livrare: " + cerere.getAdresa()
                            + (faraContact ? " [Livrare fără contact]" : "")
            ));
        }
        if (sse != null) {
            sse.publica("ALOCARE_CONFIRMATA", cerere.getJudet().getCod(), cerere.getId(),
                    "Cererea " + cerere.getCodUrmarire() + " alocată voluntarului "
                            + voluntar.getUtilizator().getNume());
        }
        return MisiuneDto.din(misiune, MisiuneService.MAXIM_INCERCARI_CONFIRMARE);
    }

    private void verificaJudetAdapostPermis(CerereAjutor cerere, Adapost adapost) {
        if (adapost.getJudet().getId().equals(cerere.getJudet().getId())) {
            return;
        }
        if (judete != null) {
            boolean eVecin = judete.findVecini(cerere.getJudet().getId()).stream()
                    .anyMatch(v -> v.getId().equals(adapost.getJudet().getId()));
            if (eVecin) {
                return;
            }
        }
        throw new StocInsuficientException("Adăpostul ales nu este în județul cererii și nici într-un județ vecin.");
    }

    private Optional<PropunereAlocareDto> propunereDacaExista(CerereAjutor cerere) {
        try {
            return Optional.of(calculeazaPropunerea(cerere));
        } catch (StocInsuficientException | VoluntarIndisponibilException faraPropunere) {
            return Optional.empty();
        }
    }

    private void valideazaVoluntarul(CerereAjutor cerere, Voluntar voluntar, Adapost principal, Adapost secundar) {
        Long volJudetId = voluntar.getJudet().getId();
        boolean judetPermis = volJudetId.equals(cerere.getJudet().getId())
                || volJudetId.equals(principal.getJudet().getId())
                || (secundar != null && volJudetId.equals(secundar.getJudet().getId()));
        if (!judetPermis) {
            throw new VoluntarIndisponibilException("Voluntarul ales nu este din județul cererii (sau al adăpostului Plan B).");
        }
        if (!esteVoluntarPotrivit(voluntar, cerere)) {
            throw new VoluntarIndisponibilException(voluntar.isDisponibil()
                    ? "Cererea are răniți: voluntarul trebuie să aibă abilitatea PRIM_AJUTOR sau MEDIC."
                    : "Voluntarul ales nu este disponibil.");
        }
    }

    private Map<Long, Stoc> blocheazaStocurile(CerereAjutor cerere, Adapost adapost) {
        List<Long> resursaIds = cerere.getResurseCerute().stream().map(rc -> rc.getResursa().getId()).toList();
        Map<Long, Stoc> blocate = new HashMap<>();
        stocuri.findPentruActualizare(adapost.getId(), resursaIds)
                .forEach(stoc -> blocate.put(stoc.getResursa().getId(), stoc));
        return blocate;
    }

    private List<Map<String, Object>> scadeStocurile(CerereAjutor cerere, Map<Long, Stoc> blocate,
                                                     Utilizator coordonator) {
        List<Map<String, Object>> modificari = new ArrayList<>();
        for (ResursaCeruta rc : cerere.getResurseCerute()) {
            Stoc stoc = blocate.get(rc.getResursa().getId());
            if (stoc == null) {
                throw new StocInsuficientException("Adăpostul ales nu are stoc de „" + rc.getResursa().getNume() + "”.");
            }
            int inainte = stoc.getCantitate();
            stocService.aplica(stoc, TipMiscare.IESIRE, rc.getCantitate(), coordonator);
            modificari.add(detalii("stocId", stoc.getId(), "resursa", rc.getResursa().getNume(),
                    "inainte", inainte, "dupa", stoc.getCantitate()));
        }
        return modificari;
    }

    private List<Map<String, Object>> scadeStocurileImpartite(
            CerereAjutor cerere, Misiune misiune,
            Adapost principal, Map<Long, Stoc> stocuriPrincipal,
            Adapost secundar, Map<Long, Stoc> stocuriSecundar,
            Utilizator coordonator, Long incidentId) {
        List<Map<String, Object>> modificari = new ArrayList<>();
        RidicareMisiune r1 = misiune.adaugaRidicare(principal, 1,
                calculeazaRuta(cerere, principal, incidentId).distantaKm());
        RidicareMisiune r2 = misiune.adaugaRidicare(secundar, 2,
                calculeazaRuta(cerere, secundar, incidentId).distantaKm());

        for (ResursaCeruta rc : cerere.getResurseCerute()) {
            Long resId = rc.getResursa().getId();
            int necesar = rc.getCantitate();
            Stoc s1 = stocuriPrincipal.get(resId);
            Stoc s2 = stocuriSecundar.get(resId);
            int disp1 = s1 == null ? 0 : Math.max(0, s1.getCantitate());
            int luat1 = Math.min(necesar, disp1);
            int ramas = necesar - luat1;

            if (luat1 > 0 && s1 != null) {
                int inainte1 = s1.getCantitate();
                stocService.aplica(s1, TipMiscare.IESIRE, luat1, coordonator);
                r1.adaugaResursa(rc.getResursa(), luat1);
                modificari.add(detalii("stocId", s1.getId(), "adapostId", principal.getId(),
                        "resursa", rc.getResursa().getNume(), "inainte", inainte1, "dupa", s1.getCantitate()));
            }
            if (ramas > 0) {
                if (s2 == null || !s2.acopera(ramas)) {
                    throw new StocInsuficientException("Cele două adăposturi nu au împreună stoc suficient pentru „"
                            + rc.getResursa().getNume() + "”.");
                }
                int inainte2 = s2.getCantitate();
                stocService.aplica(s2, TipMiscare.IESIRE, ramas, coordonator);
                r2.adaugaResursa(rc.getResursa(), ramas);
                modificari.add(detalii("stocId", s2.getId(), "adapostId", secundar.getId(),
                        "resursa", rc.getResursa().getNume(), "inainte", inainte2, "dupa", s2.getCantitate()));
            }
        }
        return modificari;
    }

    // ---------------------------------------------------------------- explicații & utilitare

    private List<RidicareMisiuneDto> construiesteRidicariDto(CerereAjutor cerere, PlanRidicari plan) {
        Map<Long, ResursaCeruta> peId = cerere.getResurseCerute().stream()
                .collect(Collectors.toMap(rc -> rc.getResursa().getId(), rc -> rc, (a, b) -> a));
        List<RidicareMisiuneDto> lista = new ArrayList<>();
        lista.add(ridicareDto(1, plan.principal(), plan.cantitatiPrincipal(), peId));
        if (plan.secundar() != null && !plan.cantitatiSecundar().isEmpty()) {
            lista.add(ridicareDto(2, plan.secundar(), plan.cantitatiSecundar(), peId));
        }
        return lista;
    }

    private static RidicareMisiuneDto ridicareDto(int ordine, CandidatAdapost candidat,
                                                  Map<Long, Integer> cantitati, Map<Long, ResursaCeruta> peId) {
        List<ResursaCerutaDto> resurse = cantitati.entrySet().stream()
                .map(e -> {
                    ResursaCeruta rc = peId.get(e.getKey());
                    return new ResursaCerutaDto(e.getKey(), rc.getResursa().getNume(),
                            e.getValue(), rc.getResursa().getUnitateMasura());
                })
                .toList();
        return new RidicareMisiuneDto(
                ordine,
                candidat.adapost().getId(),
                candidat.adapost().getNume(),
                candidat.adapost().getAdresa(),
                candidat.adapost().getJudet().getCod(),
                candidat.ruta().distantaKm(),
                resurse
        );
    }

    private static List<String> construiesteMotive(CerereAjutor cerere, StrategieAlocare strategie,
                                                   PlanRidicari plan, Voluntar voluntar) {
        List<String> motive = new ArrayList<>();
        String distText = String.format(Locale.ROOT, "%.1f km", plan.principal().ruta().distantaKm());
        if (PLAN_B_NICIUNUL.equals(plan.planB())) {
            motive.add("Cel mai apropiat adăpost din județ cu stoc complet (" + distText + ")");
        } else if (PLAN_B_JUDET_VECIN.equals(plan.planB())) {
            motive.add("Plan B — județ vecin (" + plan.principal().adapost().getJudet().getCod()
                    + "): niciun adăpost din " + cerere.getJudet().getCod()
                    + " nu are stoc complet (" + distText + ")");
        } else if (PLAN_B_IMPARTIT.equals(plan.planB()) && plan.secundar() != null) {
            motive.add("Plan B — împărțire pe 2 adăposturi (greedy): " + plan.principal().adapost().getNume()
                    + " + " + plan.secundar().adapost().getNume());
        }

        if (plan.principal().ruta().ocolireDrumBlocat()) {
            motive.add("Ruta Dijkstra ocolește drum blocat: "
                    + String.join(" → ", plan.principal().ruta().traseuLocalitati()));
        } else if (plan.principal().ruta().folositDijkstra() && !plan.principal().ruta().traseuLocalitati().isEmpty()) {
            motive.add("Rută rutieră Dijkstra: " + String.join(" → ", plan.principal().ruta().traseuLocalitati()));
        }

        Optional<Abilitate> pref = strategie.abilitatePreferata(cerere);
        if (pref.isPresent() && voluntar.areAbilitatea(pref.get())) {
            motive.add("Voluntar potrivit (" + strategie.nume() + "): abilitate " + pref.get());
        } else if (cerere.isAreRaniti()) {
            motive.add("Voluntar cu prim ajutor / medic pentru cerere cu răniți");
        } else {
            motive.add("Voluntar disponibil cu cele mai puține misiuni active");
        }
        return motive;
    }

    private RuteService.RezultatRuta calculeazaRuta(CerereAjutor cerere, Adapost adapost, Long incidentId) {
        if (rute != null) {
            return rute.calculeazaRuta(
                    adapost.getLatitudine(), adapost.getLongitudine(),
                    cerere.getLatitudine(), cerere.getLongitudine(),
                    incidentId);
        }
        double km = GeoUtil.distantaKm(cerere.getLatitudine(), cerere.getLongitudine(),
                adapost.getLatitudine(), adapost.getLongitudine());
        return new RuteService.RezultatRuta(Math.round(km * 100.0) / 100.0, false, false, List.of(), List.of());
    }

    private static void verificaNoua(CerereAjutor cerere) {
        if (!cerere.getStatus().poateTreceIn(StatusCerere.ALOCATA)) {
            throw new TranzitieInvalidaException("Doar cererile NOUA pot fi alocate (cererea este "
                    + cerere.getStatus() + ").");
        }
    }
}
