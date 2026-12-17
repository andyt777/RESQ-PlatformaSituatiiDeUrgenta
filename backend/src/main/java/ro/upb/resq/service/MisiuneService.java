package ro.upb.resq.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.CodConfirmareInvalidException;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.model.dto.MisiuneDto;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.StareVerificare;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.StatusMisiune;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Ciclul de viață al misiunii (SPEC 6.6, 6.13):
 * ACTIVA → IN_LIVRARE (voluntarul pornește) → FINALIZATA (voluntarul dă codul corect).
 * Orice altă tranziție aruncă TranzitieInvalidaException.
 */
@Service
public class MisiuneService {

    public static final int MAXIM_INCERCARI_CONFIRMARE = 5;

    static final List<StatusMisiune> IN_CURS = List.of(StatusMisiune.ACTIVA, StatusMisiune.IN_LIVRARE);

    private final MisiuneRepository misiuni;
    private final CerereAjutorRepository cereri;
    private final VoluntarRepository voluntari;
    private final UtilizatorCurent utilizatorCurent;
    private final PasswordEncoder encoder;
    private final AlertaService alerte;
    private final AuditService audit;
    private final Clock clock;
    private final ScopingJudetService scoping;
    private final EvenimenteSseService sse;
    private final TuraEfortService turaEfort;

    @Autowired
    public MisiuneService(MisiuneRepository misiuni, CerereAjutorRepository cereri, VoluntarRepository voluntari,
                          UtilizatorCurent utilizatorCurent, PasswordEncoder encoder, AlertaService alerte,
                          AuditService audit, Clock clock, ScopingJudetService scoping,
                          EvenimenteSseService sse,
                          @Autowired(required = false) TuraEfortService turaEfort) {
        this.misiuni = misiuni;
        this.cereri = cereri;
        this.voluntari = voluntari;
        this.utilizatorCurent = utilizatorCurent;
        this.encoder = encoder;
        this.alerte = alerte;
        this.audit = audit;
        this.clock = clock;
        this.scoping = scoping;
        this.sse = sse;
        this.turaEfort = turaEfort;
    }

    MisiuneService(MisiuneRepository misiuni, CerereAjutorRepository cereri, VoluntarRepository voluntari,
                   UtilizatorCurent utilizatorCurent, PasswordEncoder encoder, AlertaService alerte,
                   AuditService audit, Clock clock) {
        this(misiuni, cereri, voluntari, utilizatorCurent, encoder, alerte, audit, clock, null, null, null);
    }

    // ---------------------------------------------------------------- voluntar

    @Transactional(readOnly = true)
    public List<MisiuneDto> aleMele() {
        return misiuni.findDetaliatePentruVoluntar(voluntarCurent().getId()).stream()
                .map(m -> MisiuneDto.din(m, MAXIM_INCERCARI_CONFIRMARE))
                .toList();
    }

    @Transactional
    public MisiuneDto porneste(Long misiuneId) {
        Misiune misiune = misiuneProprie(misiuneId);
        verificaNeblocata(misiune);
        if (!misiune.getStatus().poateTreceIn(StatusMisiune.IN_LIVRARE)) {
            throw new TranzitieInvalidaException("Doar o misiune ACTIVA poate fi pornită (este " + misiune.getStatus() + ").");
        }
        misiune.setStatus(StatusMisiune.IN_LIVRARE);
        CerereAjutor cerere = misiune.getCerere();
        cerere.setStatus(StatusCerere.IN_LIVRARE);
        if (cerere.getStareVerificare() == StareVerificare.NEVERIFICATA) {
            cerere.setStareVerificare(StareVerificare.CONFIRMATA_TEREN);
        }
        audit.inregistreaza(TipActiune.PORNIRE_MISIUNE, "Misiune", misiune.getId(),
                detalii("inainte", StatusMisiune.ACTIVA, "dupa", StatusMisiune.IN_LIVRARE));
        emiteMisiune(misiune, "Misiune pornită pentru " + cerere.getCodUrmarire());
        return MisiuneDto.din(misiune, MAXIM_INCERCARI_CONFIRMARE);
    }

    /**
     * Finalizarea cu codul dat de persoana ajutată. noRollbackFor: la cod greșit, excepția
     * ajunge la client, dar încercarea numărată (și eventuala blocare) rămân salvate.
     */
    @Transactional(noRollbackFor = CodConfirmareInvalidException.class)
    public MisiuneDto finalizeaza(Long misiuneId, String codConfirmare) {
        Misiune misiune = misiuneProprie(misiuneId);
        verificaNeblocata(misiune);
        if (!misiune.getStatus().poateTreceIn(StatusMisiune.FINALIZATA)) {
            throw new TranzitieInvalidaException("Misiunea trebuie pornită înainte de finalizare (este "
                    + misiune.getStatus() + ").");
        }
        CerereAjutor cerere = misiune.getCerere();
        if (!encoder.matches(codConfirmare, cerere.getCodConfirmare())) {
            inregistreazaCodGresit(misiune);
        }
        inchide(misiune);
        audit.inregistreaza(TipActiune.FINALIZARE_MISIUNE, "Misiune", misiune.getId(),
                detalii("manual", false, "cerere", cerere.getCodUrmarire()));
        emiteMisiune(misiune, "Cererea " + cerere.getCodUrmarire() + " a fost livrată și finalizată");
        return MisiuneDto.din(misiune, MAXIM_INCERCARI_CONFIRMARE);
    }

    private void inregistreazaCodGresit(Misiune misiune) {
        CerereAjutor cerere = misiune.getCerere();
        cerere.inregistreazaIncercareGresita();
        int ramase = MAXIM_INCERCARI_CONFIRMARE - cerere.getIncercariConfirmare();
        // Rămâne în jurnal chiar dacă cererea HTTP se termină cu eroare (noRollbackFor).
        audit.inregistreaza(TipActiune.COD_CONFIRMARE_GRESIT, "Misiune", misiune.getId(), detalii(
                "incercare", cerere.getIncercariConfirmare(), "ramase", Math.max(ramase, 0), "blocata", ramase <= 0));
        if (ramase <= 0) {
            misiune.setBlocata(true);
            alerte.misiuneBlocata(misiune);
            throw new CodConfirmareInvalidException(
                    "Cod greșit. Misiunea a fost blocată, iar coordonatorul a fost anunțat.");
        }
        throw new CodConfirmareInvalidException("Cod de confirmare greșit. Mai ai " + ramase + " încercări.");
    }

    // ---------------------------------------------------------------- coordonator

    /** Deblochează o misiune blocată și resetează încercările. */
    @Transactional
    public MisiuneDto deblocheaza(Long misiuneId) {
        Misiune misiune = misiuneBlocata(misiuneId);
        if (scoping != null) {
            scoping.verificaAccesJudet(misiune.getCerere().getJudet().getCod());
        }
        if (!misiune.isBlocata()) {
            throw new TranzitieInvalidaException("Misiunea nu este blocată.");
        }
        int incercariInainte = misiune.getCerere().getIncercariConfirmare();
        misiune.setBlocata(false);
        misiune.getCerere().setIncercariConfirmare(0);
        alerte.marcheazaCititeAleMisiunii(misiune.getId());
        audit.inregistreaza(TipActiune.DEBLOCARE_MISIUNE, "Misiune", misiune.getId(),
                detalii("cerere", misiune.getCerere().getCodUrmarire(), "incercariInainte", incercariInainte));
        return MisiuneDto.din(misiune, MAXIM_INCERCARI_CONFIRMARE);
    }

    /** Pentru cetățeanul care și-a pierdut codul: coordonatorul finalizează, cu motiv obligatoriu. */
    @Transactional
    public MisiuneDto finalizeazaManual(Long misiuneId, String motiv) {
        Misiune misiune = misiuneBlocata(misiuneId);
        if (scoping != null) {
            scoping.verificaAccesJudet(misiune.getCerere().getJudet().getCod());
        }
        // Cazul „cetățeanul a pierdut codul” apare doar la livrare; o misiune nepornită nu sare peste IN_LIVRARE.
        if (!misiune.getStatus().poateTreceIn(StatusMisiune.FINALIZATA)) {
            throw new TranzitieInvalidaException("Doar o misiune în livrare se poate finaliza manual (este "
                    + misiune.getStatus() + ").");
        }
        boolean eraBlocata = misiune.isBlocata();
        misiune.setBlocata(false);
        inchide(misiune);
        alerte.marcheazaCititeAleMisiunii(misiune.getId());
        audit.inregistreaza(TipActiune.FINALIZARE_MISIUNE, "Misiune", misiune.getId(),
                detalii("manual", true, "motiv", motiv, "eraBlocata", eraBlocata,
                        "cerere", misiune.getCerere().getCodUrmarire()));
        return MisiuneDto.din(misiune, MAXIM_INCERCARI_CONFIRMARE);
    }

    // ---------------------------------------------------------------- utilitare

    /**
     * La finalizare: misiunea și cererea se închid. Voluntarul redevine disponibil doar dacă
     * nu mai are altă misiune în curs (interogarea vede deja FINALIZATA: Hibernate face flush înainte).
     */
    private void inchide(Misiune misiune) {
        LocalDateTime acum = LocalDateTime.now(clock);
        misiune.setStatus(StatusMisiune.FINALIZATA);
        misiune.setDataFinalizare(acum);
        misiune.getCerere().setStatus(StatusCerere.REZOLVATA);
        misiune.getCerere().setDataRezolvare(acum);
        Voluntar voluntar = misiune.getVoluntar();
        if (misiuni.countByVoluntarIdAndStatusIn(voluntar.getId(), IN_CURS) == 0) {
            voluntar.setDisponibil(true);
        }
        if (turaEfort != null) {
            turaEfort.inregistreazaMisiuneFinalizata(voluntar.getId());
        }
    }

    private static void verificaNeblocata(Misiune misiune) {
        if (misiune.isBlocata()) {
            throw new TranzitieInvalidaException(
                    "Misiunea este blocată după prea multe coduri greșite. Contactează coordonatorul.");
        }
    }

    /**
     * Misiunea, cererea și voluntarul ei, blocate pentru scriere, mereu în ordinea
     * misiune → cerere → voluntar. Încercările de cod simultane nu pot depăși limita, iar o
     * schimbare de nivel sau o alocare concurentă nu poate fi suprascrisă cu date vechi.
     */
    private Misiune misiuneBlocata(Long misiuneId) {
        Misiune misiune = misiuni.findByIdPentruActualizare(misiuneId)
                .orElseThrow(() -> new ResursaInexistentaException("Misiune", misiuneId));
        cereri.findByIdPentruActualizare(misiune.getCerere().getId());
        voluntari.findByIdPentruActualizare(misiune.getVoluntar().getId());
        return misiune;
    }

    /** Un voluntar poate acționa doar pe propriile misiuni. */
    private Misiune misiuneProprie(Long misiuneId) {
        Misiune misiune = misiuneBlocata(misiuneId);
        if (!misiune.apartineUtilizatorului(utilizatorCurent.id())) {
            throw new AccessDeniedException("Misiunea nu îți aparține.");
        }
        return misiune;
    }

    private void emiteMisiune(Misiune misiune, String mesaj) {
        if (sse != null && misiune.getCerere() != null && misiune.getCerere().getJudet() != null) {
            sse.publica("MISIUNE_ACTUALIZATA", misiune.getCerere().getJudet().getCod(), misiune.getId(), mesaj);
        }
    }

    private Voluntar voluntarCurent() {
        Long utilizatorId = utilizatorCurent.id();
        return voluntari.findByUtilizatorId(utilizatorId)
                .orElseThrow(() -> new ResursaInexistentaException("Profil de voluntar pentru utilizatorul", utilizatorId));
    }
}
