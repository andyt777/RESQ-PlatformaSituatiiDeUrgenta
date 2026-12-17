package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.model.entity.Alerta;
import ro.upb.resq.model.entity.CheckInSiguranta;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.entity.ZonaHarta;
import ro.upb.resq.model.enums.StareCheckIn;
import ro.upb.resq.model.enums.StatusMisiune;
import ro.upb.resq.model.enums.TipAlerta;
import ro.upb.resq.model.enums.TipZonaHarta;
import ro.upb.resq.repository.AlertaRepository;
import ro.upb.resq.repository.CheckInSigurantaRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.repository.ZonaHartaRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Check-in de siguranță („Sunt bine”) pentru voluntari (IMPLEMENTARE.md — Etapa 5):
 * locația voluntarului se folosește DOAR în timpul unei misiuni active (IN_LIVRARE), cu consimțământ explicit,
 * pentru a verifica intrarea într-o zonă INUNDATA / EXCLUDERE, și NU se salvează niciodată în bază.
 * La expirarea timer-ului, dispecerul primește alerta calmă „Voluntar fără confirmare”.
 */
@Service
public class CheckInSigurantaService {

    public static final int MINUTE_TERMEN_CHECKIN = 15;

    private final CheckInSigurantaRepository checkInuri;
    private final MisiuneRepository misiuni;
    private final VoluntarRepository voluntari;
    private final ZonaHartaRepository zoneHarta;
    private final AlertaRepository alerte;
    private final UtilizatorCurent utilizatorCurent;
    private final EvenimenteSseService sse;
    private final Clock clock;

    public CheckInSigurantaService(CheckInSigurantaRepository checkInuri,
                                   MisiuneRepository misiuni,
                                   VoluntarRepository voluntari,
                                   ZonaHartaRepository zoneHarta,
                                   AlertaRepository alerte,
                                   UtilizatorCurent utilizatorCurent,
                                   EvenimenteSseService sse,
                                   Clock clock) {
        this.checkInuri = checkInuri;
        this.misiuni = misiuni;
        this.voluntari = voluntari;
        this.zoneHarta = zoneHarta;
        this.alerte = alerte;
        this.utilizatorCurent = utilizatorCurent;
        this.sse = sse;
        this.clock = clock;
    }

    @Transactional
    public RezultatVerificareZona verificaLocatie(Long misiuneId, double latitudine, double longitudine,
                                                 boolean consimtamantLocatie) {
        if (!consimtamantLocatie) {
            throw new ValidationException(
                    "Locația este folosită exclusiv cu consimțământ explicit în timpul misiunii active și nu se stochează.");
        }
        Long uid = utilizatorCurent.obtine().getId();
        Misiune misiune = misiuni.findById(misiuneId)
                .orElseThrow(() -> new ResursaInexistentaException("Misiune", misiuneId));
        if (!misiune.apartineUtilizatorului(uid)) {
            throw new TranzitieInvalidaException("Misiunea nu îți aparține.");
        }
        if (misiune.getStatus() != StatusMisiune.IN_LIVRARE) {
            throw new TranzitieInvalidaException(
                    "Verificarea zonei de siguranță este permisă doar în timpul unei misiuni aflate ÎN LIVRARE.");
        }

        // Dacă există deja un check-in ACTIV pe misiune, îl returnăm fără a dubla timer-ul.
        Optional<CheckInSiguranta> existent = checkInuri
                .findFirstByMisiuneIdAndStareOrderByPornitLaDesc(misiuneId, StareCheckIn.ACTIV);
        if (existent.isPresent()) {
            return new RezultatVerificareZona(true, toDto(existent.get()));
        }

        ZonaHarta zonaRisc = gasesteZonaRisc(latitudine, longitudine);
        if (zonaRisc == null) {
            return new RezultatVerificareZona(false, null);
        }
        LocalDateTime acum = LocalDateTime.now(clock);
        CheckInSiguranta creat = checkInuri.save(new CheckInSiguranta(
                misiune, misiune.getVoluntar(), zonaRisc.getNume(), zonaRisc.getTip(),
                acum, acum.plusMinutes(MINUTE_TERMEN_CHECKIN)));
        return new RezultatVerificareZona(true, toDto(creat));
    }

    @Transactional
    public CheckInDto confirmaCheckIn(Long checkInId) {
        Long uid = utilizatorCurent.obtine().getId();
        CheckInSiguranta checkIn = checkInuri.findById(checkInId)
                .orElseThrow(() -> new ResursaInexistentaException("Check-in siguranță", checkInId));
        if (!checkIn.getVoluntar().getUtilizator().getId().equals(uid)) {
            throw new TranzitieInvalidaException("Acest check-in de siguranță nu îți aparține.");
        }
        if (checkIn.getStare() != StareCheckIn.CONFIRMAT) {
            checkIn.confirma(LocalDateTime.now(clock));
        }
        return toDto(checkIn);
    }

    /** Folosit și de sincronizarea offline (TipActiuneOffline.CHECKIN_SIGURANTA). */
    @Transactional
    public boolean confirmaActivPentruMisiune(Long misiuneId, Voluntar voluntar) {
        Optional<CheckInSiguranta> activ = checkInuri
                .findFirstByMisiuneIdAndStareOrderByPornitLaDesc(misiuneId, StareCheckIn.ACTIV);
        if (activ.isEmpty()) {
            return false;
        }
        CheckInSiguranta c = activ.get();
        if (!c.getVoluntar().getId().equals(voluntar.getId())) {
            throw new TranzitieInvalidaException("Misiunea nu aparține acestui voluntar.");
        }
        c.confirma(LocalDateTime.now(clock));
        return true;
    }

    @Transactional(readOnly = true)
    public List<CheckInDto> activeAleMele() {
        Long uid = utilizatorCurent.obtine().getId();
        Voluntar v = voluntari.findByUtilizatorId(uid)
                .orElseThrow(() -> new ResursaInexistentaException("Profil voluntar", uid));
        return checkInuri.findByVoluntarIdAndStareOrderByPornitLaDesc(v.getId(), StareCheckIn.ACTIV)
                .stream()
                .map(CheckInSigurantaService::toDto)
                .toList();
    }

    @Scheduled(fixedDelay = 60000)
    @SchedulerLock(name = "verificaCheckInSigurantaExpirate", lockAtLeastFor = "PT10S", lockAtMostFor = "PT2M")
    @Transactional
    public void ruleazaVerificareCheckInExpirate() {
        verificaExpirate();
    }

    @Transactional
    public int verificaExpirate() {
        LocalDateTime acum = LocalDateTime.now(clock);
        List<CheckInSiguranta> expirate = checkInuri.findByStareAndTermenLimitaBefore(StareCheckIn.ACTIV, acum);
        int alerteEmise = 0;
        for (CheckInSiguranta c : expirate) {
            c.marcheazaExpirat();
            String mesaj = "Voluntar fără confirmare: " + c.getVoluntar().getUtilizator().getNume()
                    + " (misiune #" + c.getMisiune().getId() + ", zonă " + c.getZonaNume()
                    + "). Poate fi lipsă temporară de semnal — verifică legătura telefonică.";
            Alerta alerta = alerte.save(new Alerta(c.getMisiune(), TipAlerta.VOLUNTAR_FARA_CONFIRMARE, mesaj));
            if (sse != null) {
                sse.publica("ALERTA_NOUA", c.getMisiune().getCerere().getJudet().getCod(), alerta.getId(), mesaj);
            }
            alerteEmise++;
        }
        return alerteEmise;
    }

    private ZonaHarta gasesteZonaRisc(double lat, double lon) {
        for (ZonaHarta z : zoneHarta.findAll()) {
            if (z.getTip() == TipZonaHarta.INUNDATA || z.getTip() == TipZonaHarta.EXCLUDERE) {
                try {
                    if (GeometrieUtil.punctInPoligon(lat, lon, z.getGeometrieGeojson())) {
                        return z;
                    }
                } catch (RuntimeException ignorat) {
                    // ignorăm eventuale geometrii ne-poligonale
                }
            }
        }
        return null;
    }

    private static CheckInDto toDto(CheckInSiguranta c) {
        return new CheckInDto(
                c.getId(), c.getMisiune().getId(), c.getZonaNume(), c.getTipZona().name(),
                c.getPornitLa(), c.getTermenLimita(), c.getConfirmatLa(), c.getStare().name()
        );
    }

    public record CheckInDto(
            Long id,
            Long misiuneId,
            String zonaNume,
            String tipZona,
            LocalDateTime pornitLa,
            LocalDateTime termenLimita,
            LocalDateTime confirmatLa,
            String stare
    ) {
    }

    public record RezultatVerificareZona(boolean inZonaRisc, CheckInDto checkIn) {
    }
}
