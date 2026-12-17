package ro.upb.resq.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.entity.TuraVoluntar;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.repository.TuraVoluntarRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Program, ture și limita de efort pentru voluntari (IMPLEMENTARE.md — Etapa 5).
 * Alocarea consultă {@link #estePestePrag(Long)} pentru a nu suprasolicita voluntarii.
 */
@Service
public class TuraEfortService {

    private final TuraVoluntarRepository ture;
    private final VoluntarRepository voluntari;
    private final UtilizatorCurent utilizatorCurent;
    private final ScopingJudetService scoping;
    private final Clock clock;

    public TuraEfortService(TuraVoluntarRepository ture,
                            VoluntarRepository voluntari,
                            UtilizatorCurent utilizatorCurent,
                            ScopingJudetService scoping,
                            Clock clock) {
        this.ture = ture;
        this.voluntari = voluntari;
        this.utilizatorCurent = utilizatorCurent;
        this.scoping = scoping;
        this.clock = clock;
    }

    @Transactional
    public TuraDto pornesteTuraMea(Integer pragOrePersonalizat, Integer pragMisiuniPersonalizat) {
        Voluntar v = voluntarCurent();
        Optional<TuraVoluntar> activa = ture.findFirstByVoluntarIdAndActivaTrueOrderByDataStartDesc(v.getId());
        if (activa.isPresent()) {
            return toDto(activa.get(), LocalDateTime.now(clock));
        }
        int pOre = pragOrePersonalizat != null && pragOrePersonalizat >= 1 && pragOrePersonalizat <= 16
                ? pragOrePersonalizat : v.getPragOreTura();
        int pMis = pragMisiuniPersonalizat != null && pragMisiuniPersonalizat >= 1 && pragMisiuniPersonalizat <= 20
                ? pragMisiuniPersonalizat : v.getPragMisiuniTura();
        TuraVoluntar noua = ture.save(new TuraVoluntar(v, LocalDateTime.now(clock), pOre, pMis));
        v.setDisponibil(true);
        return toDto(noua, LocalDateTime.now(clock));
    }

    @Transactional
    public TuraDto inchideTuraMea() {
        Voluntar v = voluntarCurent();
        LocalDateTime acum = LocalDateTime.now(clock);
        TuraVoluntar activa = ture.findFirstByVoluntarIdAndActivaTrueOrderByDataStartDesc(v.getId())
                .orElseThrow(() -> new ResursaInexistentaException("Tură activă", v.getId()));
        activa.inchide(acum);
        v.setDisponibil(false);
        return toDto(activa, acum);
    }

    @Transactional(readOnly = true)
    public StareEfortDto stareMea() {
        Voluntar v = voluntarCurent();
        return evalueazaEfort(v);
    }

    @Transactional(readOnly = true)
    public List<StareEfortDto> efortVoluntariAccesibili() {
        Set<String> permise = scoping.judetePermise();
        return voluntari.findAll().stream()
                .filter(v -> ScopingJudetService.permiteCod(permise, v.getJudet().getCod()))
                .map(this::evalueazaEfort)
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean estePestePrag(Long voluntarId) {
        return ture.findFirstByVoluntarIdAndActivaTrueOrderByDataStartDesc(voluntarId)
                .map(t -> t.estePestePrag(LocalDateTime.now(clock)))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public String motivPragDepasit(Long voluntarId) {
        LocalDateTime acum = LocalDateTime.now(clock);
        return ture.findFirstByVoluntarIdAndActivaTrueOrderByDataStartDesc(voluntarId)
                .filter(t -> t.estePestePrag(acum))
                .map(t -> String.format("Voluntarul a atins limita de efort pe tura curentă (%.1f/%d ore, %d/%d misiuni).",
                        t.oreLucrate(acum), t.getPragOre(), t.getMisiuniFinalizate(), t.getPragMisiuni()))
                .orElse(null);
    }

    @Transactional
    public void inregistreazaMisiuneFinalizata(Long voluntarId) {
        ture.findFirstByVoluntarIdAndActivaTrueOrderByDataStartDesc(voluntarId)
                .ifPresent(TuraVoluntar::inregistreazaMisiuneFinalizata);
    }

    private StareEfortDto evalueazaEfort(Voluntar v) {
        LocalDateTime acum = LocalDateTime.now(clock);
        Optional<TuraVoluntar> activa = ture.findFirstByVoluntarIdAndActivaTrueOrderByDataStartDesc(v.getId());
        if (activa.isEmpty()) {
            return new StareEfortDto(
                    v.getId(), v.getUtilizator().getNume(), v.getJudet().getCod(),
                    false, null, 0.0, v.getPragOreTura(), 0, v.getPragMisiuniTura(),
                    false, false, null);
        }
        TuraVoluntar t = activa.get();
        double ore = t.oreLucrate(acum);
        boolean peste = t.estePestePrag(acum);
        boolean aproape = t.esteAproapeDePrag(acum);
        String sfatPauza = peste
                ? "Ai atins limita de efort a turei. Ia o pauză — echipa preia mai departe."
                : aproape
                    ? "Ești aproape de limita turei tale. După această misiune, ia o scurtă pauză și hidratează-te."
                    : null;
        return new StareEfortDto(
                v.getId(), v.getUtilizator().getNume(), v.getJudet().getCod(),
                true, t.getId(), ore, t.getPragOre(), t.getMisiuniFinalizate(), t.getPragMisiuni(),
                aproape, peste, sfatPauza);
    }

    private Voluntar voluntarCurent() {
        Long uid = utilizatorCurent.obtine().getId();
        return voluntari.findByUtilizatorId(uid)
                .orElseThrow(() -> new ResursaInexistentaException("Profil voluntar", uid));
    }

    private static TuraDto toDto(TuraVoluntar t, LocalDateTime acum) {
        return new TuraDto(
                t.getId(), t.getVoluntar().getId(), t.getDataStart(), t.getDataSfarsit(),
                t.oreLucrate(acum), t.getPragOre(), t.getMisiuniFinalizate(), t.getPragMisiuni(),
                t.isActiva(), t.esteAproapeDePrag(acum), t.estePestePrag(acum)
        );
    }

    public record TuraDto(
            Long id,
            Long voluntarId,
            LocalDateTime dataStart,
            LocalDateTime dataSfarsit,
            double oreLucrate,
            int pragOre,
            int misiuniFinalizate,
            int pragMisiuni,
            boolean activa,
            boolean aproapeDePrag,
            boolean pestePrag
    ) {
    }

    public record StareEfortDto(
            Long voluntarId,
            String voluntarNume,
            String judetCod,
            boolean turaActiva,
            Long turaId,
            double oreLucrate,
            int pragOre,
            int misiuniFinalizate,
            int pragMisiuni,
            boolean aproapeDePrag,
            boolean pestePrag,
            String sfatPauza
    ) {
    }
}
