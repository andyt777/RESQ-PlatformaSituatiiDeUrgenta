package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import ro.upb.resq.ai.AiGatewayService;
import ro.upb.resq.ai.AsistentLlm;
import ro.upb.resq.exception.CaptchaInvalidException;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.ml.MlClient;
import ro.upb.resq.ml.PredictieTimpDto;
import ro.upb.resq.ml.PredictieUrgentaDto;
import ro.upb.resq.model.dto.CerereCoadaDto;
import ro.upb.resq.model.dto.CerereCreataDto;
import ro.upb.resq.model.dto.CerereRequest;
import ro.upb.resq.model.dto.ResursaCerutaRequest;
import ro.upb.resq.model.dto.StatusCerereDto;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.CorecturaUrgenta;
import ro.upb.resq.model.entity.Incident;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StareVerificare;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.CerereSpecificatii;
import ro.upb.resq.repository.CorecturaUrgentaRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;
import org.springframework.data.jpa.domain.Specification;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import static ro.upb.resq.service.AuditService.detalii;

@Service
public class CerereService {

    /** Câte încercări de a genera un cod de urmărire unic înainte de a renunța. */
    private static final int INCERCARI_COD_UNIC = 10;
    private static final List<StatusCerere> STATUSURI_ACTIVE = List.of(
            StatusCerere.NOUA, StatusCerere.ALOCATA, StatusCerere.IN_LIVRARE);
    /** Roboții prinși de câmpul capcană primesc același mesaj ca la un captcha greșit. */
    static final String MESAJ_RESPINS = CaptchaService.MESAJ_ESEC;

    private static final Logger log = LoggerFactory.getLogger(CerereService.class);

    private final CerereAjutorRepository cereri;
    private final JudetRepository judete;
    private final ResursaRepository resurse;
    private final CorecturaUrgentaRepository corecturi;
    private final VoluntarRepository voluntari;
    private final GeneratorCoduri generator;
    private final PasswordEncoder encoder;
    private final CaptchaService captcha;
    private final PrioritateService prioritate;
    private final AuditService audit;
    private final UtilizatorCurent utilizatorCurent;
    private final MlClient mlClient;
    private final ApplicationEventPublisher evenimente;
    private final TransactionTemplate tranzactie;
    private final Clock clock;
    private final IdempotentaCerereService idempotenta;
    private final IncidentService incidentService;
    private final ScopingJudetService scoping;
    private final EvenimenteSseService sse;
    private final ExecutorService executorVirtual;
    private final AiGatewayService aiGateway;

    @Autowired
    public CerereService(CerereAjutorRepository cereri, JudetRepository judete, ResursaRepository resurse,
                         CorecturaUrgentaRepository corecturi, VoluntarRepository voluntari,
                         GeneratorCoduri generator, PasswordEncoder encoder, CaptchaService captcha,
                         PrioritateService prioritate, AuditService audit, UtilizatorCurent utilizatorCurent,
                         MlClient mlClient, ApplicationEventPublisher evenimente,
                         PlatformTransactionManager transactionManager, Clock clock,
                         IdempotentaCerereService idempotenta, IncidentService incidentService,
                         ScopingJudetService scoping, EvenimenteSseService sse,
                         ExecutorService executorVirtual,
                         @Autowired(required = false) AiGatewayService aiGateway) {
        this.cereri = cereri;
        this.judete = judete;
        this.resurse = resurse;
        this.corecturi = corecturi;
        this.voluntari = voluntari;
        this.generator = generator;
        this.encoder = encoder;
        this.captcha = captcha;
        this.prioritate = prioritate;
        this.audit = audit;
        this.utilizatorCurent = utilizatorCurent;
        this.mlClient = mlClient;
        this.evenimente = evenimente;
        this.tranzactie = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.idempotenta = idempotenta;
        this.incidentService = incidentService;
        this.scoping = scoping;
        this.sse = sse;
        this.executorVirtual = executorVirtual;
        this.aiGateway = aiGateway;
    }

    CerereService(CerereAjutorRepository cereri, JudetRepository judete, ResursaRepository resurse,
                  CorecturaUrgentaRepository corecturi, VoluntarRepository voluntari,
                  GeneratorCoduri generator, PasswordEncoder encoder, CaptchaService captcha,
                  PrioritateService prioritate, AuditService audit, UtilizatorCurent utilizatorCurent,
                  MlClient mlClient, ApplicationEventPublisher evenimente,
                  PlatformTransactionManager transactionManager, Clock clock) {
        this(cereri, judete, resurse, corecturi, voluntari, generator, encoder, captcha,
                prioritate, audit, utilizatorCurent, mlClient, evenimente, transactionManager, clock,
                null, null, null, null, null, null);
    }

    /**
     * Salvează cererea cetățeanului și întoarce cele două coduri. Codul de confirmare
     * se păstrează doar criptat, deci acesta este singurul moment în care se vede în clar.
     *
     * <p>Intenționat FĂRĂ @Transactional pe toată metoda: validările, apelurile ML (până la ~2 s fiecare)
     * și BCrypt rulează înainte, fără tranzacție deschisă; salvarea propriu-zisă e o tranzacție scurtă.
     * Detectarea duplicatelor pornește abia după commit ({@link DetectieDuplicateListener}), deci
     * nicio eroare a ei nu poate anula cererea.
     */
    public CerereCreataDto creeaza(CerereRequest formular) {
        return creeaza(formular, null);
    }

    /**
     * Varianta idempotentă (IMPLEMENTARE.md — Etapa 1): dacă header-ul {@code Idempotency-Key}
     * a fost deja procesat și nu a expirat, întoarce rezultatul inițial fără a crea o a doua cerere.
     */
    public CerereCreataDto creeaza(CerereRequest formular, String cheieIdempotentaBruta) {
        String cheie = idempotenta == null ? null : idempotenta.normalizeazaSiValideaza(cheieIdempotentaBruta);
        if (cheie != null) {
            Optional<CerereCreataDto> existent = idempotenta.gasesteValida(cheie);
            if (existent.isPresent()) {
                return existent.get();
            }
        }

        verificaDateEtapa1(formular);
        verificaAntiAbuz(formular);
        Judet judet = judete.findByCod(formular.getJudetCod().trim().toUpperCase())
                .orElseThrow(() -> new ResursaInexistentaException("Județ", formular.getJudetCod()));
        List<Map.Entry<Resursa, Integer>> resurseCerute = cumuleazaResurse(formular.getResurse()).entrySet().stream()
                .map(e -> Map.entry(resursa(e.getKey()), e.getValue()))
                .toList();

        SugestiiMl sugestii = sugestiiMl(formular, judet);
        AsistentLlm.RezultatTraducere traducere = null;
        if (aiGateway != null) {
            try {
                traducere = aiGateway.traduceCerereInRomana(formular.getDescriere());
            } catch (RuntimeException ignorat) {
                // Traducerea e opțională; nu blochează niciodată trimiterea cererii cetățeanului.
            }
        }
        AsistentLlm.RezultatTraducere tradFinala = traducere;
        String codConfirmare = generator.codConfirmare();
        String codConfirmareCriptat = encoder.encode(codConfirmare);
        LocalDateTime acum = LocalDateTime.now(clock);

        try {
            return tranzactie.execute(status -> {
                CerereAjutor cerere = new CerereAjutor(codUrmarireUnic(), codConfirmareCriptat,
                        formular.getDescriere().trim(), formular.getAdresa().trim(),
                        formular.getLatitudine(), formular.getLongitudine(), formular.getNrPersoane(),
                        formular.isAreVulnerabili(), formular.isAreRaniti(), formular.getNivelUrgenta(), judet);
                aplicaDateEtapa1(cerere, formular, acum);
                // Cererea publică nu poate seta INSTITUTIONALA; aceasta intră exclusiv prin contul de spital.
                if (formular.getTipCerere() != null
                        && formular.getTipCerere() != ro.upb.resq.model.enums.TipCerere.INSTITUTIONALA) {
                    cerere.setTipCerere(formular.getTipCerere());
                }
                cerere.setExtragereAiFolosita(formular.isExtragereAiFolosita());
                if (tradFinala != null) {
                    cerere.setLimbaDetectata(tradFinala.limbaDetectata());
                    if (tradFinala.tradus() && tradFinala.traducereRo() != null && !tradFinala.traducereRo().isBlank()) {
                        cerere.setTraducereRo(tradFinala.traducereRo());
                    }
                }
                if (incidentService != null) {
                    Incident incidentActiv = incidentService.gasesteIncidentActivPentruPunct(
                            judet.getCod(), formular.getLatitudine(), formular.getLongitudine());
                    if (incidentActiv != null) {
                        cerere.setIncident(incidentActiv);
                    }
                }
                resurseCerute.forEach(e -> cerere.adaugaResursaCeruta(e.getKey(), e.getValue()));
                sugestii.aplicaPe(cerere);
                CerereAjutor salvata = cereri.save(cerere);
                CerereCreataDto raspuns = new CerereCreataDto(
                        salvata.getCodUrmarire(), codConfirmare, salvata.getTimpEstimatMinute());
                if (idempotenta != null && cheie != null) {
                    idempotenta.salveazaInTranzactiaCurenta(cheie, salvata, raspuns);
                }
                // Ascultătorul @TransactionalEventListener(AFTER_COMMIT) rulează doar dacă tranzacția reușește.
                evenimente.publishEvent(new CerereSalvataEvent(salvata.getId(), judet.getId()));
                if (sse != null) {
                    sse.publica("CERERE_NOUA", judet.getCod(), salvata.getId(),
                            "Cerere nouă " + salvata.getCodUrmarire() + " (" + salvata.getNivelUrgenta() + ")");
                }
                return raspuns;
            });
        } catch (DataIntegrityViolationException conflict) {
            if (idempotenta != null && cheie != null) {
                Optional<CerereCreataDto> castigator = idempotenta.gasesteValida(cheie);
                if (castigator.isPresent()) {
                    return castigator.get();
                }
            }
            throw conflict;
        }
    }

    private static void verificaDateEtapa1(CerereRequest formular) {
        if (Boolean.FALSE.equals(formular.getConsimtamantGdpr())) {
            throw new ValidationException("consimtamantGdpr: consimțământul pentru prelucrarea datelor este obligatoriu");
        }
        if (formular.isRaportatPentruAltcineva()) {
            if (formular.getRaportorNume() == null || formular.getRaportorNume().isBlank()) {
                throw new ValidationException("raportorNume: numele persoanei care raportează este obligatoriu");
            }
            if (formular.getRaportorContact() == null || formular.getRaportorContact().isBlank()) {
                throw new ValidationException("raportorContact: contactul persoanei care raportează este obligatoriu");
            }
        }
    }

    private static void aplicaDateEtapa1(CerereAjutor cerere, CerereRequest formular, LocalDateTime acum) {
        boolean consimtamant = Boolean.TRUE.equals(formular.getConsimtamantGdpr());
        cerere.setConsimtamantGdpr(consimtamant);
        cerere.setDataConsimtamant(consimtamant ? acum : null);
        cerere.setRaportatPentruAltcineva(formular.isRaportatPentruAltcineva());
        if (formular.isRaportatPentruAltcineva()) {
            cerere.setRaportorNume(formular.getRaportorNume());
            cerere.setRaportorContact(formular.getRaportorContact());
            cerere.setBeneficiarNume(formular.getBeneficiarNume());
        }
    }

    /** Rezultatele ML pentru o cerere nouă; câmpurile null înseamnă „ML nu a răspuns”. */
    private record SugestiiMl(NivelUrgenta nivel, Double incredere, String cuvinteCheie, Integer minuteEstimate) {

        void aplicaPe(CerereAjutor cerere) {
            if (nivel != null) {
                cerere.setNivelSugeratMl(nivel);
                cerere.setIncrederePrognozaMl(incredere);
                cerere.setCuvinteCheieMl(cuvinteCheie);
            }
            if (minuteEstimate != null) {
                cerere.setTimpEstimatMinute(minuteEstimate);
            }
        }
    }

    /**
     * Apelează ML pentru urgență din text și timp estimat ÎN PARALEL cu {@link CompletableFuture}
     * (IMPLEMENTARE.md — Etapa 3), ÎNAINTE de tranzacția de salvare; dacă ML e oprit sau depășește
     * timeout-ul, câmpurile *Ml rămân null și cererea se salvează normal (SPEC 8.8).
     */
    private SugestiiMl sugestiiMl(CerereRequest formular, Judet judet) {
        String descriere = formular.getDescriere().trim();
        int ora = LocalDateTime.now(clock).getHour();
        long activeJudet = cereri.countByJudetIdAndStatusIn(judet.getId(), STATUSURI_ACTIVE);
        long voluntariDisp = voluntari.countByJudetIdAndDisponibilTrue(judet.getId());

        CompletableFuture<Optional<PredictieUrgentaDto>> viitorUrgenta = pornesteAsync(() -> {
            try {
                return mlClient.clasificaUrgenta(descriere);
            } catch (RuntimeException ex) {
                log.warn("Clasificarea ML a urgenței a eșuat; cererea continuă fără sugestie: {}", ex.getMessage());
                return Optional.empty();
            }
        });
        CompletableFuture<Optional<PredictieTimpDto>> viitorTimp = pornesteAsync(() -> {
            try {
                return mlClient.estimeazaTimp(formular.getNivelUrgenta(), judet.getCod(), formular.getNrPersoane(),
                        formular.isAreRaniti(), ora, activeJudet, voluntariDisp);
            } catch (RuntimeException ex) {
                log.warn("Estimarea ML a timpului de rezolvare a eșuat: {}", ex.getMessage());
                return Optional.empty();
            }
        });

        NivelUrgenta nivel = null;
        Double incredere = null;
        String cuvinte = null;
        Integer minute = null;
        try {
            CompletableFuture.allOf(viitorUrgenta, viitorTimp).get(3, TimeUnit.SECONDS);
            PredictieUrgentaDto p = viitorUrgenta.getNow(Optional.empty()).orElse(null);
            if (p != null && p.getNivelSugerat() != null) {
                nivel = p.getNivelSugerat();
                incredere = p.getIncredere();
                String toate = String.join(", ", p.getCuvinteCheie());
                cuvinte = toate.length() > 500 ? toate.substring(0, 500) : toate;
            }
            minute = viitorTimp.getNow(Optional.empty())
                    .map(PredictieTimpDto::getMinuteEstimate)
                    .orElse(null);
        } catch (Exception ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.warn("Apelurile paralele ML nu au finalizat în timp util: {}", ex.getMessage());
        }
        return new SugestiiMl(nivel, incredere, cuvinte, minute);
    }

    private <T> CompletableFuture<T> pornesteAsync(java.util.function.Supplier<T> sarcina) {
        return executorVirtual != null
                ? CompletableFuture.supplyAsync(sarcina, executorVirtual)
                : CompletableFuture.supplyAsync(sarcina);
    }

    /**
     * Întâi captcha-ul (care se consumă oricum), apoi câmpul capcană. Câmpul capcană completat dă
     * exact același răspuns ca un captcha greșit, ca robotul să nu afle ce l-a dat de gol.
     */
    private void verificaAntiAbuz(CerereRequest formular) {
        captcha.verifica(formular.getCaptchaId(), formular.getCaptchaRaspuns());
        if (formular.getWebsite() != null && !formular.getWebsite().isBlank()) {
            log.info("Cerere respinsă: câmpul capcană a fost completat.");
            throw new CaptchaInvalidException(MESAJ_RESPINS);
        }
    }

    @Transactional(readOnly = true)
    public StatusCerereDto statusDupaCod(String codUrmarire) {
        String cod = codUrmarire.trim().toUpperCase();
        return cereri.findByCodUrmarire(cod)
                .map(StatusCerereDto::din)
                .orElseThrow(() -> new ResursaInexistentaException("Cerere", cod));
    }

    /**
     * Coordonatorul schimbă nivelul. Sugestia ML NU schimbă singură scorul (6.4); dar când
     * coordonatorul alege alt nivel decât cel sugerat, alegerea lui devine un exemplu etichetat (8.6).
     * Un nivel identic cu cel curent nu schimbă nimic (nici corectură, nici audit).
     */
    @Transactional
    public CerereCoadaDto schimbaNivel(Long cerereId, NivelUrgenta nivelNou) {
        // Cu blocare: altfel, o alocare confirmată între timp ar fi suprascrisă cu statusul vechi (NOUA).
        CerereAjutor cerere = cereri.findByIdPentruActualizare(cerereId)
                .orElseThrow(() -> new ResursaInexistentaException("Cerere", cerereId));
        if (scoping != null) {
            scoping.verificaAccesJudet(cerere.getJudet().getCod());
        }
        if (!cerere.getStatus().esteActiva()) {
            throw new TranzitieInvalidaException("Nivelul se poate schimba doar la o cerere activă.");
        }
        NivelUrgenta inainte = cerere.getNivelUrgenta();
        LocalDateTime acum = LocalDateTime.now(clock);
        if (nivelNou == inainte) {
            return CerereCoadaDto.din(cerere, prioritate.scor(cerere, acum), prioritate.minuteAsteptare(cerere, acum));
        }
        cerere.setNivelUrgenta(nivelNou);

        RezultatCorectura corectura = actualizeazaCorectura(cerere, nivelNou);
        audit.inregistreaza(TipActiune.SCHIMBARE_NIVEL, "CerereAjutor", cerere.getId(), detalii(
                "inainte", inainte, "dupa", nivelNou, "sugestieMl", cerere.getNivelSugeratMl(),
                "corecturaSalvata", corectura == RezultatCorectura.SALVATA || corectura == RezultatCorectura.ACTUALIZATA,
                "corectura", corectura));
        if (sse != null) {
            sse.publica("CERERE_ACTUALIZATA", cerere.getJudet().getCod(), cerere.getId(),
                    "Nivel actualizat pentru " + cerere.getCodUrmarire() + ": " + nivelNou);
        }

        return CerereCoadaDto.din(cerere, prioritate.scor(cerere, acum),
                prioritate.minuteAsteptare(cerere, acum), prioritate.descompune(cerere, acum));
    }

    /**
     * Actualizează starea de verificare (NEVERIFICATA / CONFIRMATA_TEREN / CONFIRMATA_OFICIAL).
     * Conform IMPLEMENTARE.md (Etapa 2), starea de verificare nu scade niciodată automat scorul de prioritate.
     */
    @Transactional
    public CerereCoadaDto actualizeazaVerificare(Long cerereId, StareVerificare stareNoua) {
        CerereAjutor cerere = cereri.findByIdPentruActualizare(cerereId)
                .orElseThrow(() -> new ResursaInexistentaException("Cerere", cerereId));
        if (scoping != null) {
            scoping.verificaAccesJudet(cerere.getJudet().getCod());
        }
        StareVerificare inainte = cerere.getStareVerificare();
        LocalDateTime acum = LocalDateTime.now(clock);
        if (inainte != stareNoua) {
            cerere.setStareVerificare(stareNoua);
            audit.inregistreaza(TipActiune.VERIFICARE_CERERE, "CerereAjutor", cerere.getId(),
                    detalii("inainte", inainte, "dupa", stareNoua));
            if (sse != null) {
                sse.publica("CERERE_ACTUALIZATA", cerere.getJudet().getCod(), cerere.getId(),
                        "Verificare " + cerere.getCodUrmarire() + ": " + stareNoua);
            }
        }
        return CerereCoadaDto.din(cerere, prioritate.scor(cerere, acum),
                prioritate.minuteAsteptare(cerere, acum), prioritate.descompune(cerere, acum));
    }

    /**
     * Toate cererile (inclusiv REZOLVATA) pentru Harta incidentelor, filtrate opțional
     * și izolate pe județele atribuite coordonatorului (IMPLEMENTARE.md — Etapa 2).
     */
    @Transactional(readOnly = true)
    public List<CerereCoadaDto> harta(String judetCod, StatusCerere status, NivelUrgenta nivel,
                                      StareVerificare stareVerificare, Long resursaId, Long incidentId,
                                      LocalDate de, LocalDate pana) {
        Set<String> judetePermise = scoping == null
                ? (judetCod == null || judetCod.isBlank() ? null : Set.of(judetCod.trim().toUpperCase()))
                : scoping.rezolvaFiltruJudet(judetCod);
        LocalDateTime inceput = de == null ? null : de.atStartOfDay();
        LocalDateTime sfarsitExclusiv = pana == null ? null : pana.plusDays(1).atStartOfDay();

        Specification<CerereAjutor> spec = Specification.<CerereAjutor>unrestricted()
                .and(CerereSpecificatii.dinJudete(judetePermise))
                .and(CerereSpecificatii.cuStatus(status))
                .and(CerereSpecificatii.cuNivel(nivel))
                .and(CerereSpecificatii.cuStareVerificare(stareVerificare))
                .and(CerereSpecificatii.cuResursa(resursaId))
                .and(CerereSpecificatii.dinIncident(incidentId))
                .and(CerereSpecificatii.createInInterval(inceput, sfarsitExclusiv));

        LocalDateTime acum = LocalDateTime.now(clock);
        return cereri.findAll(spec).stream()
                .map(c -> CerereCoadaDto.din(c, prioritate.scor(c, acum), prioritate.minuteAsteptare(c, acum)))
                .sorted(Comparator.comparingDouble(CerereCoadaDto::getScor).reversed()
                        .thenComparing(CerereCoadaDto::getDataCreare))
                .toList();
    }

    /** Ce s-a întâmplat cu exemplul etichetat al cererii la o schimbare de nivel. */
    enum RezultatCorectura { NICIUNA, SALVATA, ACTUALIZATA, STEARSA }

    /**
     * O cerere are cel mult o corectură nefolosită: dacă există, se actualizează (coordonatorul s-a
     * răzgândit înainte de reantrenare); dacă noul nivel coincide cu sugestia ML, corectura veche
     * nu mai e adevărată și se șterge. Corecturile deja folosite la antrenare nu se ating.
     */
    private RezultatCorectura actualizeazaCorectura(CerereAjutor cerere, NivelUrgenta nivelNou) {
        Optional<CorecturaUrgenta> nefolosita =
                corecturi.findFirstByCerereIdAndFolositaLaAntrenareFalseOrderByIdDesc(cerere.getId());
        if (nivelNou == cerere.getNivelSugeratMl()) {
            nefolosita.ifPresent(corecturi::delete);
            return nefolosita.isPresent() ? RezultatCorectura.STEARSA : RezultatCorectura.NICIUNA;
        }
        if (nefolosita.isPresent()) {
            nefolosita.get().reeticheteaza(nivelNou, utilizatorCurent.obtine());
            return RezultatCorectura.ACTUALIZATA;
        }
        corecturi.save(new CorecturaUrgenta(cerere, cerere.getNivelSugeratMl(), nivelNou, utilizatorCurent.obtine()));
        return RezultatCorectura.SALVATA;
    }

    /**
     * Dacă aceeași resursă apare de mai multe ori în formular, cantitățile se adună.
     * LinkedHashMap păstrează ordinea în care au fost alese resursele.
     */
    static Map<Long, Integer> cumuleazaResurse(List<ResursaCerutaRequest> cerute) {
        Map<Long, Integer> cantitati = new LinkedHashMap<>();
        for (ResursaCerutaRequest rc : cerute) {
            cantitati.merge(rc.getResursaId(), rc.getCantitate(), Integer::sum);
        }
        return cantitati;
    }

    private String codUrmarireUnic() {
        for (int i = 0; i < INCERCARI_COD_UNIC; i++) {
            String cod = generator.codUrmarire();
            if (!cereri.existsByCodUrmarire(cod)) {
                return cod;
            }
        }
        throw new IllegalStateException("Nu s-a putut genera un cod de urmărire unic.");
    }

    private Resursa resursa(Long id) {
        return resurse.findById(id).orElseThrow(() -> new ResursaInexistentaException("Resursă", id));
    }
}
