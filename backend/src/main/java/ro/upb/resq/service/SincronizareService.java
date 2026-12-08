package ro.upb.resq.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import ro.upb.resq.exception.CodConfirmareInvalidException;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.model.dto.ActiuneOfflineRequest;
import ro.upb.resq.model.dto.MisiuneDto;
import ro.upb.resq.model.dto.RezultatActiuneOfflineDto;
import ro.upb.resq.model.entity.ActiuneOffline;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.TipActiuneOffline;
import ro.upb.resq.repository.ActiuneOfflineRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Procesează în ordine acțiunile făcute offline de un voluntar (SPEC 7.3).
 * Fiecare acțiune rulează în tranzacția ei proprie prin MisiuneService, iar rezultatul
 * se salvează după (voluntar, id acțiune) pentru idempotență la retrimiteri.
 */
@Service
public class SincronizareService {

    private static final Pattern COD_SASE_CIFRE = Pattern.compile("^\\d{6}$");
    private static final int LUNGIME_MAXIMA_MESAJ = 500;

    private final MisiuneService misiuneService;
    private final ActiuneOfflineRepository actiuniOffline;
    private final VoluntarRepository voluntari;
    private final UtilizatorCurent utilizatorCurent;
    private final Clock clock;

    public SincronizareService(MisiuneService misiuneService, ActiuneOfflineRepository actiuniOffline,
                               VoluntarRepository voluntari, UtilizatorCurent utilizatorCurent, Clock clock) {
        this.misiuneService = misiuneService;
        this.actiuniOffline = actiuniOffline;
        this.voluntari = voluntari;
        this.utilizatorCurent = utilizatorCurent;
        this.clock = clock;
    }

    public List<RezultatActiuneOfflineDto> sincronizeaza(List<ActiuneOfflineRequest> actiuni) {
        Voluntar voluntar = voluntarCurent();
        List<RezultatActiuneOfflineDto> rezultate = new ArrayList<>();
        for (ActiuneOfflineRequest actiune : actiuni) {
            rezultate.add(proceseaza(voluntar, actiune));
        }
        return rezultate;
    }

    private RezultatActiuneOfflineDto proceseaza(Voluntar voluntar, ActiuneOfflineRequest actiune) {
        Optional<ActiuneOffline> existenta = actiuniOffline.findByVoluntarIdAndCodActiune(
                voluntar.getId(), actiune.getId());
        if (existenta.isPresent()) {
            return RezultatActiuneOfflineDto.dejaProcesata(existenta.get());
        }

        RezultatActiuneOfflineDto rezultat;
        try {
            MisiuneDto misiune = executa(actiune);
            rezultat = RezultatActiuneOfflineDto.reusita(actiune, misiune);
        } catch (CodConfirmareInvalidException | TranzitieInvalidaException | ResursaInexistentaException
                 | AccessDeniedException | IllegalArgumentException ex) {
            rezultat = RezultatActiuneOfflineDto.esuata(actiune, limiteazaMesaj(ex.getMessage()));
        }

        salveazaEvidenta(voluntar, actiune, rezultat);
        return rezultat;
    }

    private MisiuneDto executa(ActiuneOfflineRequest actiune) {
        if (actiune.getTip() == TipActiuneOffline.PORNIRE) {
            return misiuneService.porneste(actiune.getMisiuneId());
        }
        String cod = actiune.getCodConfirmare();
        if (cod == null || !COD_SASE_CIFRE.matcher(cod).matches()) {
            throw new IllegalArgumentException("Codul de confirmare trebuie să aibă exact 6 cifre.");
        }
        return misiuneService.finalizeaza(actiune.getMisiuneId(), cod);
    }

    private void salveazaEvidenta(Voluntar voluntar, ActiuneOfflineRequest actiune, RezultatActiuneOfflineDto rezultat) {
        try {
            actiuniOffline.save(new ActiuneOffline(
                    actiune.getId(),
                    voluntar,
                    actiune.getMisiuneId(),
                    actiune.getTip(),
                    rezultat.isSucces(),
                    limiteazaMesaj(rezultat.getMesaj()),
                    actiune.getMoment(),
                    LocalDateTime.now(clock)));
        } catch (DataIntegrityViolationException duplicatConcurent) {
            // Alt fir al aceluiași telefon a retrimis deja exact aceeași acțiune.
        }
    }

    private Voluntar voluntarCurent() {
        Long utilizatorId = utilizatorCurent.id();
        return voluntari.findByUtilizatorId(utilizatorId)
                .orElseThrow(() -> new ResursaInexistentaException("Profil de voluntar pentru utilizatorul", utilizatorId));
    }

    private static String limiteazaMesaj(String mesaj) {
        if (mesaj == null || mesaj.length() <= LUNGIME_MAXIMA_MESAJ) {
            return mesaj;
        }
        return mesaj.substring(0, LUNGIME_MAXIMA_MESAJ);
    }
}
