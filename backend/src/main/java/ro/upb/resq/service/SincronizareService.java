package ro.upb.resq.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import ro.upb.resq.exception.CodConfirmareInvalidException;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.model.dto.ActiuneOfflineRequest;
import ro.upb.resq.model.dto.MisiuneDto;
import ro.upb.resq.model.dto.RezultatActiuneOfflineDto;
import ro.upb.resq.model.entity.ActiuneOffline;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.StatusMisiune;
import ro.upb.resq.model.enums.TipActiuneOffline;
import ro.upb.resq.repository.ActiuneOfflineRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Procesează în ordine acțiunile făcute offline de un voluntar (SPEC 7.3).
 *
 * Fiecare acțiune rulează într-o tranzacție proprie, în care:
 * 1. misiunea se blochează (aceeași ordine de blocare ca în MisiuneService: misiune → cerere → voluntar);
 * 2. se inserează evidența (voluntar, id acțiune) – cheia unică e „lacătul” împotriva retrimiterilor simultane;
 * 3. se execută acțiunea prin MisiuneService (care se alătură tranzacției);
 * 4. se completează rezultatul în evidență.
 * Astfel acțiunea și evidența ei se salvează împreună sau deloc: o retrimitere nu poate executa acțiunea de două ori.
 */
@Service
public class SincronizareService {

    public static final String MESAJ_DEJA_IN_STARE = "Misiunea era deja în starea cerută.";
    /** Același mesaj pentru „nu există” și „nu e a ta”: nu dezvăluim ce misiuni există. */
    public static final String MESAJ_INACCESIBILA = "Misiunea nu există sau nu îți aparține.";
    public static final String MESAJ_CONFLICT = "Conflict temporar cu o altă operație. Acțiunea va fi retrimisă.";
    public static final String MESAJ_COD_INVALID = "Codul de confirmare trebuie să aibă exact 6 cifre.";
    /** Evidențele mai vechi de atât se șterg; o retrimitere ulterioară e acoperită de idempotența pe stare. */
    static final Duration PASTRARE_EVIDENTA = Duration.ofDays(30);

    private static final Pattern COD_SASE_CIFRE = Pattern.compile("^\\d{6}$");
    private static final int LUNGIME_MAXIMA_MESAJ = 500;
    private static final Logger log = LoggerFactory.getLogger(SincronizareService.class);

    private final MisiuneService misiuneService;
    private final MisiuneRepository misiuni;
    private final ActiuneOfflineRepository actiuniOffline;
    private final VoluntarRepository voluntari;
    private final UtilizatorCurent utilizatorCurent;
    private final TransactionTemplate tranzactie;
    private final Clock clock;
    private final CheckInSigurantaService checkInService;

    @Autowired
    public SincronizareService(MisiuneService misiuneService, MisiuneRepository misiuni,
                               ActiuneOfflineRepository actiuniOffline, VoluntarRepository voluntari,
                               UtilizatorCurent utilizatorCurent, PlatformTransactionManager managerTranzactii,
                               Clock clock,
                               @Autowired(required = false) CheckInSigurantaService checkInService) {
        this.misiuneService = misiuneService;
        this.misiuni = misiuni;
        this.actiuniOffline = actiuniOffline;
        this.voluntari = voluntari;
        this.utilizatorCurent = utilizatorCurent;
        this.tranzactie = new TransactionTemplate(managerTranzactii);
        this.clock = clock;
        this.checkInService = checkInService;
    }

    SincronizareService(MisiuneService misiuneService, MisiuneRepository misiuni,
                        ActiuneOfflineRepository actiuniOffline, VoluntarRepository voluntari,
                        UtilizatorCurent utilizatorCurent, PlatformTransactionManager managerTranzactii,
                        Clock clock) {
        this(misiuneService, misiuni, actiuniOffline, voluntari, utilizatorCurent, managerTranzactii, clock, null);
    }

    /** Fără @Transactional aici: fiecare acțiune are tranzacția ei, ca o eroare să nu anuleze tot lotul. */
    public List<RezultatActiuneOfflineDto> sincronizeaza(List<ActiuneOfflineRequest> actiuni) {
        Long utilizatorId = utilizatorCurent.id();
        Voluntar voluntar = voluntari.findByUtilizatorId(utilizatorId)
                .orElseThrow(() -> new ResursaInexistentaException("Profil de voluntar pentru utilizatorul", utilizatorId));
        List<RezultatActiuneOfflineDto> rezultate = new ArrayList<>();
        for (ActiuneOfflineRequest actiune : actiuni) {
            rezultate.add(proceseaza(voluntar.getId(), utilizatorId, actiune));
        }
        return rezultate;
    }

    /** Curățenie zilnică (03:30): evidențele de idempotență mai vechi de 30 de zile. */
    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void curataEvidenteVechi() {
        int sterse = actiuniOffline.stergeProcesateInainte(LocalDateTime.now(clock).minus(PASTRARE_EVIDENTA));
        if (sterse > 0) {
            log.info("Șterse {} evidențe de acțiuni offline mai vechi de {} zile.", sterse, PASTRARE_EVIDENTA.toDays());
        }
    }

    // ---------------------------------------------------------------- o acțiune

    private RezultatActiuneOfflineDto proceseaza(Long voluntarId, Long utilizatorId, ActiuneOfflineRequest actiune) {
        // Drum rapid pentru retrimiterile obișnuite (secvențiale); concurența e tratată de cheia unică.
        Optional<RezultatActiuneOfflineDto> deja = rezultatSalvat(voluntarId, actiune);
        if (deja.isPresent()) {
            return deja.get();
        }
        try {
            return tranzactie.execute(status -> executaAtomic(voluntarId, utilizatorId, actiune));
        } catch (ActiuneRespinsa respinsa) {
            // Tranzacția acțiunii s-a anulat; eșecul se memorează separat (dacă are sens).
            return respinsa.memoreaza ? memoreazaEsec(voluntarId, actiune, respinsa.rezultat) : respinsa.rezultat;
        } catch (DataIntegrityViolationException duplicat) {
            // Altă cerere a procesat deja aceeași acțiune (cheia unică). Dacă încă nu e vizibilă, clientul reîncearcă.
            return rezultatSalvat(voluntarId, actiune).orElseGet(() -> conflict(actiune, duplicat));
        } catch (OptimisticLockingFailureException | PessimisticLockingFailureException blocare) {
            // Nu se memorează nimic: clientul păstrează acțiunea în coadă și o retrimite.
            return conflict(actiune, blocare);
        }
    }

    /** Rulează în tranzacția deschisă de TransactionTemplate. */
    private RezultatActiuneOfflineDto executaAtomic(Long voluntarId, Long utilizatorId, ActiuneOfflineRequest actiune) {
        Misiune misiune = misiuni.findByIdPentruActualizare(actiune.getMisiuneId())
                .filter(m -> m.apartineUtilizatorului(utilizatorId))
                .orElseThrow(() -> new ActiuneRespinsa(
                        RezultatActiuneOfflineDto.esuata(actiune, MESAJ_INACCESIBILA), false));

        // INSERT imediat (flush): o retrimitere simultană se oprește aici, pe cheia unică.
        ActiuneOffline evidenta = actiuniOffline.saveAndFlush(evidentaNoua(voluntarId, actiune, false, null));

        RezultatActiuneOfflineDto rezultat;
        if (esteDejaInStareaCeruta(misiune, actiune.getTip())) {
            rezultat = RezultatActiuneOfflineDto.reusita(actiune,
                    MisiuneDto.din(misiune, MisiuneService.MAXIM_INCERCARI_CONFIRMARE));
            rezultat.setMesaj(MESAJ_DEJA_IN_STARE);
        } else {
            rezultat = executa(misiune, actiune);
        }
        evidenta.inregistreazaRezultat(rezultat.isSucces(), limiteazaMesaj(rezultat.getMesaj()));
        return rezultat;
    }

    /**
     * Idempotență pe stare: telefonul poate retrimite o acțiune al cărei rezultat nu l-a primit
     * (sau a cărei evidență a expirat). Starea țintă deja atinsă înseamnă succes, nu eroare de tranziție.
     */
    static boolean esteDejaInStareaCeruta(Misiune misiune, TipActiuneOffline tip) {
        StatusMisiune status = misiune.getStatus();
        return switch (tip) {
            case PORNIRE -> status == StatusMisiune.IN_LIVRARE || status == StatusMisiune.FINALIZATA;
            case FINALIZARE -> status == StatusMisiune.FINALIZATA;
            case CHECKIN_SIGURANTA -> false;
        };
    }

    /**
     * Execută acțiunea în tranzacția curentă.
     * - Cod greșit: MisiuneService are noRollbackFor, deci tranzacția NU e marcată pentru anulare;
     *   încercarea numărată, auditul, eventuala blocare și evidența acțiunii se salvează împreună.
     *   O retrimitere a aceleiași acțiuni primește rezultatul memorat și nu mai consumă o încercare.
     * - Orice altă excepție din MisiuneService marchează tranzacția „rollback-only”; o propagăm
     *   (ActiuneRespinsa), tranzacția se anulează, iar eșecul se memorează într-o tranzacție separată.
     */
    private RezultatActiuneOfflineDto executa(Misiune misiune, ActiuneOfflineRequest actiune) {
        try {
            if (actiune.getTip() == TipActiuneOffline.PORNIRE) {
                return RezultatActiuneOfflineDto.reusita(actiune, misiuneService.porneste(actiune.getMisiuneId()));
            }
            if (actiune.getTip() == TipActiuneOffline.CHECKIN_SIGURANTA) {
                if (checkInService != null) {
                    checkInService.confirmaActivPentruMisiune(misiune.getId(), misiune.getVoluntar());
                }
                RezultatActiuneOfflineDto r = RezultatActiuneOfflineDto.reusita(actiune,
                        MisiuneDto.din(misiune, MisiuneService.MAXIM_INCERCARI_CONFIRMARE));
                r.setMesaj("Confirmare „Sunt bine” sincronizată.");
                return r;
            }
            String cod = actiune.getCodConfirmare();
            if (cod == null || !COD_SASE_CIFRE.matcher(cod).matches()) {
                throw new ActiuneRespinsa(RezultatActiuneOfflineDto.esuata(actiune, MESAJ_COD_INVALID), true);
            }
            return RezultatActiuneOfflineDto.reusita(actiune, misiuneService.finalizeaza(actiune.getMisiuneId(), cod));
        } catch (CodConfirmareInvalidException codGresit) {
            return RezultatActiuneOfflineDto.esuata(actiune, limiteazaMesaj(codGresit.getMessage()));
        } catch (TranzitieInvalidaException tranzitie) {
            throw new ActiuneRespinsa(RezultatActiuneOfflineDto.esuata(actiune, limiteazaMesaj(tranzitie.getMessage())), true);
        } catch (ResursaInexistentaException | AccessDeniedException inaccesibila) {
            throw new ActiuneRespinsa(RezultatActiuneOfflineDto.esuata(actiune, MESAJ_INACCESIBILA), false);
        }
    }

    /** Eșec definitiv (ex. tranziție invalidă): memorat, ca retrimiterea să primească același răspuns. */
    private RezultatActiuneOfflineDto memoreazaEsec(Long voluntarId, ActiuneOfflineRequest actiune,
                                                   RezultatActiuneOfflineDto rezultat) {
        try {
            tranzactie.executeWithoutResult(status -> actiuniOffline.saveAndFlush(
                    evidentaNoua(voluntarId, actiune, false, limiteazaMesaj(rezultat.getMesaj()))));
            return rezultat;
        } catch (DataIntegrityViolationException duplicat) {
            return rezultatSalvat(voluntarId, actiune).orElse(rezultat);
        } catch (OptimisticLockingFailureException | PessimisticLockingFailureException blocare) {
            // Eșecul rămâne nememorat; o retrimitere va primi același răspuns din starea misiunii.
            return rezultat;
        }
    }

    private RezultatActiuneOfflineDto conflict(ActiuneOfflineRequest actiune, RuntimeException cauza) {
        log.info("Acțiunea offline {} pe misiunea {} nu s-a putut procesa acum ({}); clientul o va retrimite.",
                actiune.getId(), actiune.getMisiuneId(), cauza.getClass().getSimpleName());
        return RezultatActiuneOfflineDto.esuata(actiune, MESAJ_CONFLICT);
    }

    private Optional<RezultatActiuneOfflineDto> rezultatSalvat(Long voluntarId, ActiuneOfflineRequest actiune) {
        return actiuniOffline.findByVoluntarIdAndCodActiune(voluntarId, actiune.getId())
                .map(RezultatActiuneOfflineDto::dejaProcesata);
    }

    private ActiuneOffline evidentaNoua(Long voluntarId, ActiuneOfflineRequest actiune, boolean succes, String mesaj) {
        return new ActiuneOffline(
                actiune.getId(),
                voluntari.getReferenceById(voluntarId),
                actiune.getMisiuneId(),
                actiune.getTip(),
                succes,
                mesaj,
                actiune.getMoment(),
                LocalDateTime.now(clock));
    }

    private static String limiteazaMesaj(String mesaj) {
        if (mesaj == null || mesaj.length() <= LUNGIME_MAXIMA_MESAJ) {
            return mesaj;
        }
        return mesaj.substring(0, LUNGIME_MAXIMA_MESAJ);
    }

    /**
     * Acțiune respinsă de regulile de business: anulează tranzacția acțiunii (inclusiv evidența inserată)
     * și poartă rezultatul către apelant. memoreaza=false pentru „misiune inexistentă/străină”: nu salvăm
     * nimic despre misiuni la care voluntarul nu are acces (iar cheia străină n-ar permite oricum).
     */
    private static final class ActiuneRespinsa extends RuntimeException {

        private final transient RezultatActiuneOfflineDto rezultat;
        private final boolean memoreaza;

        ActiuneRespinsa(RezultatActiuneOfflineDto rezultat, boolean memoreaza) {
            super(rezultat.getMesaj(), null, false, false);
            this.rezultat = rezultat;
            this.memoreaza = memoreaza;
        }
    }
}
