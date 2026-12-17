package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.FeedbackSugestie;
import ro.upb.resq.model.entity.Localitate;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.model.enums.TipSugestieFeedback;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.FeedbackSugestieRepository;
import ro.upb.resq.repository.LocalitateRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Extensii ML clasic (IMPLEMENTARE.md — Etapa 4):
 * 1) Feedback 👍 / 👎 pe sugestiile AI/ML (salvat și folosit la evaluare/reantrenare);
 * 2) Prognoza cererilor pe zone (poziționare preventivă a voluntarilor);
 * 3) Sugestii de mutare a stocurilor între adăposturi (cu confirmare umană explicită).
 */
@Service
public class MlExtinsService {

    private final FeedbackSugestieRepository feedbackRepo;
    private final CerereAjutorRepository cereri;
    private final LocalitateRepository localitati;
    private final VoluntarRepository voluntari;
    private final AdapostRepository adaposturi;
    private final StocRepository stocuri;
    private final StocService stocService;
    private final ScopingJudetService scoping;
    private final UtilizatorCurent utilizatorCurent;
    private final AuditService audit;
    private final Clock clock;

    public MlExtinsService(FeedbackSugestieRepository feedbackRepo,
                           CerereAjutorRepository cereri,
                           LocalitateRepository localitati,
                           VoluntarRepository voluntari,
                           AdapostRepository adaposturi,
                           StocRepository stocuri,
                           StocService stocService,
                           ScopingJudetService scoping,
                           UtilizatorCurent utilizatorCurent,
                           AuditService audit,
                           Clock clock) {
        this.feedbackRepo = feedbackRepo;
        this.cereri = cereri;
        this.localitati = localitati;
        this.voluntari = voluntari;
        this.adaposturi = adaposturi;
        this.stocuri = stocuri;
        this.stocService = stocService;
        this.scoping = scoping;
        this.utilizatorCurent = utilizatorCurent;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public FeedbackDto inregistreazaFeedback(TipSugestieFeedback tip, Long entitateId, boolean util, String comentariu) {
        Utilizator autor = utilizatorCurent.obtine();
        FeedbackSugestie salvat = feedbackRepo.save(new FeedbackSugestie(
                tip, entitateId, util,
                comentariu == null ? null : comentariu.trim(),
                autor, LocalDateTime.now(clock)));
        return new FeedbackDto(salvat.getId(), salvat.getTipSugestie().name(), salvat.getEntitateId(),
                salvat.isUtil(), salvat.getComentariu(), autor.getNume(), salvat.getCreatLa());
    }

    @Transactional(readOnly = true)
    public List<SumarFeedbackDto> sumarFeedback() {
        Map<TipSugestieFeedback, SumarFeedbackDto> map = new EnumMap<>(TipSugestieFeedback.class);
        for (TipSugestieFeedback tip : TipSugestieFeedback.values()) {
            long poz = feedbackRepo.countByTipSugestieAndUtilTrue(tip);
            long neg = feedbackRepo.countByTipSugestieAndUtilFalse(tip);
            long tot = poz + neg;
            double rata = tot == 0 ? 0.0 : Math.round((poz * 1000.0) / tot) / 10.0;
            map.put(tip, new SumarFeedbackDto(tip.name(), poz, neg, tot, rata));
        }
        return new ArrayList<>(map.values());
    }

    /**
     * Estimează presiunea cererilor pe localități din ultimele 24h vs ultimele 7 zile și
     * recomandă unde să fie poziționați voluntarii disponibili.
     */
    @Transactional(readOnly = true)
    public List<PrognozaZonaDto> prognozaCereriPeZone(String judetCod) {
        if (judetCod != null && !judetCod.isBlank()) {
            scoping.verificaAccesJudet(judetCod);
        }
        Set<String> permise = scoping.judetePermise();
        LocalDateTime acum = LocalDateTime.now(clock);
        LocalDateTime deLa24h = acum.minusHours(24);
        LocalDateTime deLa72h = acum.minusHours(72);

        List<CerereAjutor> recente = cereri.findAll().stream()
                .filter(c -> c.getDataCreare().isAfter(deLa72h))
                .filter(c -> ScopingJudetService.permiteCod(permise, c.getJudet().getCod()))
                .filter(c -> judetCod == null || judetCod.isBlank() || judetCod.equalsIgnoreCase(c.getJudet().getCod()))
                .toList();

        List<Voluntar> volDisp = voluntari.findAll().stream()
                .filter(Voluntar::isDisponibil)
                .filter(v -> ScopingJudetService.permiteCod(permise, v.getJudet().getCod()))
                .toList();

        List<Localitate> locs = localitati.findAll().stream()
                .filter(l -> ScopingJudetService.permiteCod(permise, l.getJudet().getCod()))
                .filter(l -> judetCod == null || judetCod.isBlank() || judetCod.equalsIgnoreCase(l.getJudet().getCod()))
                .toList();

        List<PrognozaZonaDto> rezultat = new ArrayList<>();
        for (Localitate loc : locs) {
            List<CerereAjutor> inZona = recente.stream()
                    .filter(c -> GeoUtil.distantaKm(loc.getLatitudine(), loc.getLongitudine(),
                            c.getLatitudine(), c.getLongitudine()) <= 12.0)
                    .toList();
            long in24h = inZona.stream().filter(c -> c.getDataCreare().isAfter(deLa24h)).count();
            long active = inZona.stream().filter(c -> c.getStatus() == StatusCerere.NOUA).count();
            long critice = inZona.stream().filter(c -> "CRITIC".equals(c.getNivelUrgenta().name())
                    && c.getStatus() != StatusCerere.REZOLVATA).count();
            long volInJudet = volDisp.stream().filter(v -> v.getJudet().getId().equals(loc.getJudet().getId())).count();

            // Prognoză simplă bazată pe media mobilă + impuls recent + cereri active nealocate
            double mediePe24h = inZona.size() / 3.0;
            int estimatUrmatoarele6h = (int) Math.ceil((in24h * 0.65 + mediePe24h * 0.35) * 0.35 + active * 0.4);
            if (estimatUrmatoarele6h == 0 && active == 0) {
                continue;
            }
            String recomandare;
            if (critice > 0 || estimatUrmatoarele6h >= 3) {
                recomandare = "Poziționează preventiv cel puțin 2 echipaje lângă " + loc.getNume()
                        + " (" + critice + " cereri critice / " + volInJudet + " voluntari disponibili în județ).";
            } else {
                recomandare = "Monitorizare activă: 1 voluntar de rezervă recomandat în zona " + loc.getNume() + ".";
            }
            rezultat.add(new PrognozaZonaDto(
                    loc.getId(), loc.getNume(), loc.getJudet().getCod(),
                    loc.getLatitudine(), loc.getLongitudine(),
                    (int) in24h, (int) active, estimatUrmatoarele6h,
                    (int) volInJudet, recomandare));
        }
        rezultat.sort(Comparator.comparingInt(PrognozaZonaDto::cereriEstimate6h).reversed()
                .thenComparingInt(PrognozaZonaDto::cereriActive).reversed());
        return rezultat.stream().limit(10).toList();
    }

    /**
     * Identifică adăposturile cu stoc sub prag și propune mutarea surplusului din alt adăpost
     * apropiat (doar sugestie; transferul efectiv necesită confirmare umană).
     */
    @Transactional(readOnly = true)
    public List<SugestieTransferStocDto> sugestiiTransferStoc(String judetCod) {
        if (judetCod != null && !judetCod.isBlank()) {
            scoping.verificaAccesJudet(judetCod);
        }
        Set<String> permise = scoping.judetePermise();
        List<Stoc> toate = stocuri.findAll().stream()
                .filter(s -> ScopingJudetService.permiteCod(permise, s.getAdapost().getJudet().getCod()))
                .filter(s -> judetCod == null || judetCod.isBlank()
                        || judetCod.equalsIgnoreCase(s.getAdapost().getJudet().getCod()))
                .toList();

        List<Stoc> deficitare = toate.stream().filter(Stoc::esteSubPrag).toList();
        List<SugestieTransferStocDto> sugestii = new ArrayList<>();

        for (Stoc destinatie : deficitare) {
            int necesar = Math.max(5, destinatie.getResursa().getPragAlerta() * 2 - destinatie.getCantitate());
            Stoc ceaMaiBunaSursa = toate.stream()
                    .filter(s -> !s.getId().equals(destinatie.getId()))
                    .filter(s -> s.getResursa().getId().equals(destinatie.getResursa().getId()))
                    .filter(s -> s.getCantitate() > s.getResursa().getPragAlerta() * 2)
                    .min(Comparator.comparingDouble(s -> GeoUtil.distantaKm(
                            s.getAdapost().getLatitudine(), s.getAdapost().getLongitudine(),
                            destinatie.getAdapost().getLatitudine(), destinatie.getAdapost().getLongitudine())))
                    .orElse(null);
            if (ceaMaiBunaSursa == null) {
                continue;
            }
            int surplusDisponibil = ceaMaiBunaSursa.getCantitate() - ceaMaiBunaSursa.getResursa().getPragAlerta() * 2;
            int cantitateTransfer = Math.min(necesar, surplusDisponibil);
            if (cantitateTransfer <= 0) {
                continue;
            }
            double distKm = Math.round(GeoUtil.distantaKm(
                    ceaMaiBunaSursa.getAdapost().getLatitudine(), ceaMaiBunaSursa.getAdapost().getLongitudine(),
                    destinatie.getAdapost().getLatitudine(), destinatie.getAdapost().getLongitudine()) * 10.0) / 10.0;

            sugestii.add(new SugestieTransferStocDto(
                    ceaMaiBunaSursa.getId(),
                    ceaMaiBunaSursa.getAdapost().getId(),
                    ceaMaiBunaSursa.getAdapost().getNume(),
                    ceaMaiBunaSursa.getAdapost().getJudet().getCod(),
                    ceaMaiBunaSursa.getCantitate(),
                    destinatie.getId(),
                    destinatie.getAdapost().getId(),
                    destinatie.getAdapost().getNume(),
                    destinatie.getAdapost().getJudet().getCod(),
                    destinatie.getCantitate(),
                    destinatie.getResursa().getNume(),
                    destinatie.getResursa().getUnitateMasura(),
                    cantitateTransfer,
                    distKm,
                    destinatie.getAdapost().getNume() + " este sub prag (" + destinatie.getCantitate()
                            + "/" + destinatie.getResursa().getPragAlerta() + "), iar "
                            + ceaMaiBunaSursa.getAdapost().getNume() + " are surplus de " + surplusDisponibil + "."
            ));
        }
        sugestii.sort(Comparator.comparingDouble(SugestieTransferStocDto::distantaKm));
        return sugestii;
    }

    /** Execută atomic un transfer de stoc aprobat explicit de coordonator (fără deadlock). */
    @Transactional
    public void executaTransferStoc(Long stocSursaId, Long stocDestinatieId, int cantitate) {
        if (stocSursaId.equals(stocDestinatieId)) {
            throw new ValidationException("Stocul sursă și stocul destinație nu pot fi identice.");
        }
        if (cantitate < 1) {
            throw new ValidationException("Cantitatea transferată trebuie să fie cel puțin 1.");
        }
        // Blocare în ordinea crescătoare a ID-urilor
        Stoc s1 = stocuri.findByIdPentruActualizare(Math.min(stocSursaId, stocDestinatieId))
                .orElseThrow(() -> new ResursaInexistentaException("Stoc", Math.min(stocSursaId, stocDestinatieId)));
        Stoc s2 = stocuri.findByIdPentruActualizare(Math.max(stocSursaId, stocDestinatieId))
                .orElseThrow(() -> new ResursaInexistentaException("Stoc", Math.max(stocSursaId, stocDestinatieId)));
        Stoc sursa = s1.getId().equals(stocSursaId) ? s1 : s2;
        Stoc destinatie = s1.getId().equals(stocDestinatieId) ? s1 : s2;

        scoping.verificaAccesJudet(sursa.getAdapost().getJudet().getCod());
        scoping.verificaAccesJudet(destinatie.getAdapost().getJudet().getCod());

        if (!sursa.getResursa().getId().equals(destinatie.getResursa().getId())) {
            throw new ValidationException("Transferul este permis doar între stocuri ale aceleiași resurse.");
        }
        Utilizator coordonator = utilizatorCurent.obtine();
        stocService.aplica(sursa, TipMiscare.IESIRE, cantitate, coordonator);
        stocService.aplica(destinatie, TipMiscare.INTRARE, cantitate, coordonator);

        Adapost aSursa = adaposturi.findById(sursa.getAdapost().getId()).orElse(sursa.getAdapost());
        Adapost aDest = adaposturi.findById(destinatie.getAdapost().getId()).orElse(destinatie.getAdapost());
        audit.inregistreaza(TipActiune.TRANSFER_STOC_SUGESTIE, "Stoc", destinatie.getId(),
                detalii("sursaStocId", sursa.getId(), "sursaAdapost", aSursa.getNume(),
                        "destinatieStocId", destinatie.getId(), "destinatieAdapost", aDest.getNume(),
                        "resursa", sursa.getResursa().getNume(), "cantitate", cantitate));
    }

    public record FeedbackDto(
            Long id,
            String tipSugestie,
            Long entitateId,
            boolean util,
            String comentariu,
            String autorNume,
            LocalDateTime creatLa
    ) {
    }

    public record SumarFeedbackDto(
            String tipSugestie,
            long pozitive,
            long negative,
            long total,
            double rataAprobareProcent
    ) {
    }

    public record PrognozaZonaDto(
            Long localitateId,
            String localitate,
            String judetCod,
            double latitudine,
            double longitudine,
            int cereriUltimele24h,
            int cereriActive,
            int cereriEstimate6h,
            int voluntariDisponibiliJudet,
            String recomandare
    ) {
    }

    public record SugestieTransferStocDto(
            Long stocSursaId,
            Long adapostSursaId,
            String adapostSursaNume,
            String judetSursa,
            int cantitateSursa,
            Long stocDestinatieId,
            Long adapostDestinatieId,
            String adapostDestinatieNume,
            String judetDestinatie,
            int cantitateDestinatie,
            String resursaNume,
            String unitateMasura,
            int cantitateSugerata,
            double distantaKm,
            String motiv
    ) {
    }
}
