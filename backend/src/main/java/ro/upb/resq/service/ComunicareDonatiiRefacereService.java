package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.AnuntOficial;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Incident;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.OfertaDonatie;
import ro.upb.resq.model.entity.PagubaRefacere;
import ro.upb.resq.model.entity.PromisiuneDonatie;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.entity.ResursaCeruta;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.CategorieAnunt;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.AnuntOficialRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.IncidentRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.OfertaDonatieRepository;
import ro.upb.resq.repository.PagubaRefacereRepository;
import ro.upb.resq.repository.PromisiuneDonatieRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Anunțuri oficiale, lista publică „De ce avem nevoie” (separată strict de oferte, cu eticheta
 * „STOP donații” împotriva „celui de-al doilea dezastru”), promisiuni pe interval orar și faza de refacere.
 */
@Service
public class ComunicareDonatiiRefacereService {

    /** Cel mult 3 transporturi programate în același interval la un adăpost, ca să nu blocăm rampa. */
    public static final int MAX_TRANSPORTURI_INTERVAL = 3;

    public record AnuntDto(Long id, String titlu, String continut, CategorieAnunt categorie, String limba,
                           String judetCod, Long incidentId, String autorNume, LocalDateTime publicatLa) {}
    public record AnuntRequest(String titlu, String continut, CategorieAnunt categorie, String limba,
                               String judetCod, Long incidentId) {}

    /** Nevoie verificată (calculată din stocuri + cereri active), separată de ofertele donatorilor. */
    public record NevoieVerificataDto(Long resursaId, String resursaNume, String unitateMasura,
                                      int stocActual, int tintaRecomandata, int cerutActiv,
                                      int procentAcoperire, String statusDonatie, String mesajPublic) {}

    public record OfertaDto(Long id, String donatorNume, String donatorContact, Long resursaId, String resursaNume,
                            int cantitate, String judetCod, String observatii, String stare, LocalDateTime creataLa) {}
    public record OfertaRequest(String donatorNume, String donatorContact, Long resursaId,
                                Integer cantitate, String judetCod, String observatii) {}

    public record PromisiuneDto(Long id, String donatorNume, String donatorContact, Long adapostId, String adapostNume,
                                Long resursaId, String resursaNume, int cantitate,
                                LocalDateTime intervalStart, LocalDateTime intervalSfarsit,
                                String stare, LocalDateTime creataLa) {}
    public record PromisiuneRequest(String donatorNume, String donatorContact, Long adapostId, Long resursaId,
                                    Integer cantitate, LocalDateTime intervalStart, LocalDateTime intervalSfarsit) {}

    public record PagubaDto(Long id, Long incidentId, String incidentNume, String judetCod, String locatie,
                            String categorie, String severitate, String descriere, String nevoieTermenLung,
                            Long estimareCostRon, String stare, String raportatDe, LocalDateTime creatLa) {}
    public record PagubaRequest(Long incidentId, String locatie, String categorie, String severitate,
                                String descriere, String nevoieTermenLung, Long estimareCostRon) {}

    private final AnuntOficialRepository anunturi;
    private final StocRepository stocuri;
    private final CerereAjutorRepository cereri;
    private final ResursaRepository resurse;
    private final AdapostRepository adaposturi;
    private final JudetRepository judete;
    private final IncidentRepository incidente;
    private final OfertaDonatieRepository oferte;
    private final PromisiuneDonatieRepository promisiuni;
    private final PagubaRefacereRepository pagube;
    private final UtilizatorCurent utilizatorCurent;
    private final AuditService audit;

    public ComunicareDonatiiRefacereService(AnuntOficialRepository anunturi, StocRepository stocuri,
                                            CerereAjutorRepository cereri, ResursaRepository resurse,
                                            AdapostRepository adaposturi, JudetRepository judete,
                                            IncidentRepository incidente, OfertaDonatieRepository oferte,
                                            PromisiuneDonatieRepository promisiuni, PagubaRefacereRepository pagube,
                                            UtilizatorCurent utilizatorCurent, AuditService audit) {
        this.anunturi = anunturi;
        this.stocuri = stocuri;
        this.cereri = cereri;
        this.resurse = resurse;
        this.adaposturi = adaposturi;
        this.judete = judete;
        this.incidente = incidente;
        this.oferte = oferte;
        this.promisiuni = promisiuni;
        this.pagube = pagube;
        this.utilizatorCurent = utilizatorCurent;
        this.audit = audit;
    }

    // ---- 1. Anunțuri oficiale publice ----

    @Transactional(readOnly = true)
    public List<AnuntDto> listeazaAnunturi(String judetCod, String limba, CategorieAnunt categorie) {
        return anunturi.gasesteActive().stream()
                .filter(a -> judetCod == null || judetCod.isBlank() || a.getJudet() == null
                        || a.getJudet().getCod().equalsIgnoreCase(judetCod.trim()))
                .filter(a -> limba == null || limba.isBlank() || a.getLimba().equalsIgnoreCase(limba.trim()))
                .filter(a -> categorie == null || a.getCategorie() == categorie)
                .map(a -> new AnuntDto(a.getId(), a.getTitlu(), a.getContinut(), a.getCategorie(), a.getLimba(),
                        a.getJudet() == null ? null : a.getJudet().getCod(),
                        a.getIncident() == null ? null : a.getIncident().getId(),
                        a.getAutor().getNume(), a.getPublicatLa()))
                .toList();
    }

    @Transactional
    public AnuntDto publicaAnunt(AnuntRequest req) {
        if (req == null || blank(req.titlu()) || blank(req.continut()) || req.categorie() == null) {
            throw new ValidationException("Titlul, conținutul și categoria anunțului sunt obligatorii.");
        }
        Utilizator autor = utilizatorCurent.obtine();
        Judet j = (req.judetCod() == null || req.judetCod().isBlank()) ? null
                : judete.findByCodIgnoreCase(req.judetCod().trim())
                .orElseThrow(() -> new ResursaInexistentaException("Județ inexistent: " + req.judetCod()));
        Incident inc = req.incidentId() == null ? null : incidente.findById(req.incidentId()).orElse(null);
        AnuntOficial a = anunturi.save(new AnuntOficial(
                req.titlu().trim(), req.continut().trim(), req.categorie(), req.limba(), j, inc, autor));
        audit.inregistreaza(TipActiune.PUBLICARE_ANUNT, "AnuntOficial", a.getId(),
                detalii("categorie", a.getCategorie().name(), "limba", a.getLimba()));
        return new AnuntDto(a.getId(), a.getTitlu(), a.getContinut(), a.getCategorie(), a.getLimba(),
                j == null ? null : j.getCod(), inc == null ? null : inc.getId(), autor.getNume(), a.getPublicatLa());
    }

    // ---- 2. „De ce avem nevoie” — Nevoi verificate + eticheta STOP donații ----

    @Transactional(readOnly = true)
    public List<NevoieVerificataDto> calculeazaNevoiVerificate(String judetCod) {
        List<Stoc> listaStocuri = stocuri.findToateCuDetalii().stream()
                .filter(s -> judetCod == null || judetCod.isBlank()
                        || s.getAdapost().getJudet().getCod().equalsIgnoreCase(judetCod.trim()))
                .toList();
        Map<Long, Integer> totalStoc = new HashMap<>();
        Map<Long, Integer> nrAdaposturi = new HashMap<>();
        for (Stoc s : listaStocuri) {
            Long rid = s.getResursa().getId();
            totalStoc.merge(rid, s.getCantitate(), Integer::sum);
            nrAdaposturi.merge(rid, 1, Integer::sum);
        }
        Map<Long, Integer> cerutActiv = new HashMap<>();
        for (CerereAjutor c : cereri.findAll()) {
            if (c.getStatus() == StatusCerere.NOUA || c.getStatus() == StatusCerere.ALOCATA) {
                if (judetCod != null && !judetCod.isBlank()
                        && !c.getJudet().getCod().equalsIgnoreCase(judetCod.trim())) {
                    continue;
                }
                for (ResursaCeruta rc : c.getResurseCerute()) {
                    cerutActiv.merge(rc.getResursa().getId(), rc.getCantitate(), Integer::sum);
                }
            }
        }
        List<NevoieVerificataDto> rezultat = new ArrayList<>();
        for (Resursa r : resurse.findAll()) {
            int stoc = totalStoc.getOrDefault(r.getId(), 0);
            int adap = Math.max(1, nrAdaposturi.getOrDefault(r.getId(), 1));
            int cerut = cerutActiv.getOrDefault(r.getId(), 0);
            int tinta = Math.max(r.getPragAlerta() * adap * 3, r.getPragAlerta() * 2 + cerut);
            int procent = tinta == 0 ? 100 : (int) Math.round((stoc * 100.0) / tinta);
            String status;
            String mesaj;
            if (procent >= 120) {
                status = "STOP_DONATII";
                mesaj = "STOP donații — nu mai aduceți " + r.getNume().toLowerCase()
                        + " (stoc " + procent + "% din capacitate, depozitul e plin).";
            } else if (procent < 50 || stoc < cerut) {
                status = "URGENT";
                mesaj = "Nevoie urgentă: lipsesc aprox. " + Math.max(1, tinta - stoc)
                        + " " + r.getUnitateMasura() + " de " + r.getNume().toLowerCase() + ".";
            } else if (procent < 90) {
                status = "NEVOIE_MODERATA";
                mesaj = "Stoc în scădere (" + procent + "%) — donațiile programate sunt binevenite.";
            } else {
                status = "SUFICIENT";
                mesaj = "Stoc suficient momentan (" + procent + "%).";
            }
            rezultat.add(new NevoieVerificataDto(r.getId(), r.getNume(), r.getUnitateMasura(),
                    stoc, tinta, cerut, procent, status, mesaj));
        }
        rezultat.sort(Comparator.comparingInt(NevoieVerificataDto::procentAcoperire));
        return rezultat;
    }

    // ---- 3. Oferte & Promisiuni de donație pe interval orar ----

    @Transactional(readOnly = true)
    public List<OfertaDto> listeazaOferte() {
        return oferte.gasesteToate().stream()
                .map(o -> new OfertaDto(o.getId(), o.getDonatorNume(), o.getDonatorContact(),
                        o.getResursa().getId(), o.getResursa().getNume(), o.getCantitate(),
                        o.getJudet().getCod(), o.getObservatii(), o.getStare(), o.getCreataLa()))
                .toList();
    }

    @Transactional
    public OfertaDto creeazaOferta(OfertaRequest req) {
        if (req == null || blank(req.donatorNume()) || blank(req.donatorContact())
                || req.resursaId() == null || req.cantitate() == null || req.cantitate() < 1
                || blank(req.judetCod())) {
            throw new ValidationException("Datele donatorului, resursa, cantitatea și județul sunt obligatorii.");
        }
        Resursa r = resurse.findById(req.resursaId())
                .orElseThrow(() -> new ResursaInexistentaException("Resursă inexistentă: " + req.resursaId()));
        Judet j = judete.findByCodIgnoreCase(req.judetCod().trim())
                .orElseThrow(() -> new ResursaInexistentaException("Județ inexistent: " + req.judetCod()));
        OfertaDonatie o = oferte.save(new OfertaDonatie(
                req.donatorNume().trim(), req.donatorContact().trim(), r, req.cantitate(), j,
                req.observatii() == null ? null : req.observatii().trim()));
        return new OfertaDto(o.getId(), o.getDonatorNume(), o.getDonatorContact(),
                r.getId(), r.getNume(), o.getCantitate(), j.getCod(), o.getObservatii(), o.getStare(), o.getCreataLa());
    }

    @Transactional(readOnly = true)
    public List<PromisiuneDto> listeazaPromisiuni() {
        return promisiuni.gasesteToate().stream()
                .map(p -> new PromisiuneDto(p.getId(), p.getDonatorNume(), p.getDonatorContact(),
                        p.getAdapost().getId(), p.getAdapost().getNume(), p.getResursa().getId(),
                        p.getResursa().getNume(), p.getCantitate(), p.getIntervalStart(),
                        p.getIntervalSfarsit(), p.getStare(), p.getCreataLa()))
                .toList();
    }

    @Transactional
    public PromisiuneDto programeazaPromisiune(PromisiuneRequest req) {
        if (req == null || blank(req.donatorNume()) || blank(req.donatorContact())
                || req.adapostId() == null || req.resursaId() == null || req.cantitate() == null || req.cantitate() < 1
                || req.intervalStart() == null || req.intervalSfarsit() == null) {
            throw new ValidationException("Adăpostul, resursa, cantitatea și intervalul orar sunt obligatorii.");
        }
        if (!req.intervalSfarsit().isAfter(req.intervalStart())) {
            throw new ValidationException("Sfârșitul intervalului trebuie să fie după început.");
        }
        Adapost a = adaposturi.findById(req.adapostId())
                .orElseThrow(() -> new ResursaInexistentaException("Adăpost inexistent: " + req.adapostId()));
        Resursa r = resurse.findById(req.resursaId())
                .orElseThrow(() -> new ResursaInexistentaException("Resursă inexistentă: " + req.resursaId()));
        // Protecție „STOP donații” dacă adăpostul are deja >= 120% din ținta resursei (3 * pragAlerta).
        stocuri.findByAdapostIdAndResursaId(a.getId(), r.getId()).ifPresent(st -> {
            int pragStop = Math.max(1, r.getPragAlerta() * 3) * 120 / 100;
            if (st.getCantitate() >= pragStop) {
                throw new ValidationException("STOP donații pentru " + r.getNume() + " la " + a.getNume()
                        + " (depozitul depășește 120% capacitate). Alege alt adăpost sau altă resursă.");
            }
        });
        long suprapuneri = promisiuni.numaraSuprapuneriInterval(a.getId(), req.intervalStart(), req.intervalSfarsit());
        if (suprapuneri >= MAX_TRANSPORTURI_INTERVAL) {
            throw new ValidationException("Intervalul ales este deja ocupat de " + suprapuneri
                    + " transporturi la " + a.getNume() + ". Alege alt interval orar ca să nu blocăm descărcarea.");
        }
        PromisiuneDonatie p = promisiuni.save(new PromisiuneDonatie(
                req.donatorNume().trim(), req.donatorContact().trim(), a, r,
                req.cantitate(), req.intervalStart(), req.intervalSfarsit()));
        return new PromisiuneDto(p.getId(), p.getDonatorNume(), p.getDonatorContact(),
                a.getId(), a.getNume(), r.getId(), r.getNume(), p.getCantitate(),
                p.getIntervalStart(), p.getIntervalSfarsit(), p.getStare(), p.getCreataLa());
    }

    // ---- 4. Faza de refacere post-incident ----

    @Transactional(readOnly = true)
    public List<PagubaDto> listeazaPagube(Long incidentId) {
        return pagube.gasesteToate().stream()
                .filter(p -> incidentId == null || p.getIncident().getId().equals(incidentId))
                .map(p -> new PagubaDto(p.getId(), p.getIncident().getId(), p.getIncident().getNume(),
                        p.getJudet().getCod(), p.getLocatie(), p.getCategorie(), p.getSeveritate(),
                        p.getDescriere(), p.getNevoieTermenLung(), p.getEstimareCostRon(),
                        p.getStare(), p.getRaportatDe().getNume(), p.getCreatLa()))
                .toList();
    }

    @Transactional
    public PagubaDto adaugaPaguba(PagubaRequest req) {
        if (req == null || req.incidentId() == null || blank(req.locatie()) || blank(req.categorie())
                || blank(req.severitate()) || blank(req.descriere()) || blank(req.nevoieTermenLung())) {
            throw new ValidationException("Incidentul, locația, categoria, severitatea, descrierea și nevoia pe termen lung sunt obligatorii.");
        }
        Incident inc = incidente.findById(req.incidentId())
                .orElseThrow(() -> new ResursaInexistentaException("Incident inexistent: " + req.incidentId()));
        Utilizator autor = utilizatorCurent.obtine();
        PagubaRefacere p = pagube.save(new PagubaRefacere(
                inc, inc.getJudet(), req.locatie().trim(), req.categorie().trim().toUpperCase(),
                req.severitate().trim().toUpperCase(), req.descriere().trim(),
                req.nevoieTermenLung().trim(), req.estimareCostRon(), autor));
        return new PagubaDto(p.getId(), inc.getId(), inc.getNume(), inc.getJudet().getCod(), p.getLocatie(),
                p.getCategorie(), p.getSeveritate(), p.getDescriere(), p.getNevoieTermenLung(),
                p.getEstimareCostRon(), p.getStare(), autor.getNume(), p.getCreatLa());
    }

    private boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
