package ro.upb.resq.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.config.ConfigurareIncident;
import ro.upb.resq.config.ConfigurareIncidentFactory;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.model.dto.IncidentDto;
import ro.upb.resq.model.dto.IncidentRequest;
import ro.upb.resq.model.dto.ZonaHartaDto;
import ro.upb.resq.model.dto.ZonaHartaRequest;
import ro.upb.resq.model.dto.ZonaTacutaDto;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Incident;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Localitate;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.ZonaHarta;
import ro.upb.resq.model.enums.StareIncident;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.model.enums.TipZonaHarta;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.IncidentRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.LocalitateRepository;
import ro.upb.resq.repository.ZonaHartaRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Gestionarea incidentelor majore, a zonelor de pe hartă și a detecției „Zonelor tăcute”
 * (IMPLEMENTARE.md — Etapa 2).
 */
@Service
public class IncidentService {

    /** Raza (km) în jurul centrului unei localități pentru a considera că există un semnal de acolo. */
    private static final double RAZA_LOCALITATE_KM = 6.0;

    private final IncidentRepository incidente;
    private final ZonaHartaRepository zone;
    private final LocalitateRepository localitati;
    private final CerereAjutorRepository cereri;
    private final JudetRepository judete;
    private final ConfigurareIncidentFactory configurari;
    private final ScopingJudetService scoping;
    private final UtilizatorCurent utilizatorCurent;
    private final AuditService audit;

    public IncidentService(IncidentRepository incidente, ZonaHartaRepository zone,
                           LocalitateRepository localitati, CerereAjutorRepository cereri,
                           JudetRepository judete, ConfigurareIncidentFactory configurari,
                           ScopingJudetService scoping, UtilizatorCurent utilizatorCurent,
                           AuditService audit) {
        this.incidente = incidente;
        this.zone = zone;
        this.localitati = localitati;
        this.cereri = cereri;
        this.judete = judete;
        this.configurari = configurari;
        this.scoping = scoping;
        this.utilizatorCurent = utilizatorCurent;
        this.audit = audit;
    }

    public List<ConfigurareIncident> configurariDisponibile() {
        return configurari.toate();
    }

    @Transactional(readOnly = true)
    public List<IncidentDto> listeaza(StareIncident stare, String judetCod) {
        Set<String> permise = scoping.rezolvaFiltruJudet(judetCod);
        List<Incident> gasite;
        if (permise == null) {
            gasite = incidente.findAllByOrderByInceputDesc();
        } else if (permise.isEmpty()) {
            return List.of();
        } else {
            gasite = incidente.findByJudetCodInOrderByInceputDesc(permise);
        }
        return gasite.stream()
                .filter(i -> stare == null || i.getStare() == stare)
                .map(i -> IncidentDto.din(i, cereri.countByIncidentId(i.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public IncidentDto obtine(Long id) {
        Incident incident = gasesteCuAcces(id);
        return IncidentDto.din(incident, cereri.countByIncidentId(incident.getId()));
    }

    /**
     * Declară un incident nou și atașează automat toate cererile active din județ
     * aflate în interiorul poligonului incidentului (dacă nu aparțin deja altui incident).
     */
    @Transactional
    public IncidentDto creeaza(IncidentRequest req) {
        String codJudet = req.getJudetCod().trim().toUpperCase(Locale.ROOT);
        Judet judet = judete.findByCod(codJudet)
                .orElseThrow(() -> new ResursaInexistentaException("Județ", codJudet));
        scoping.verificaAccesJudet(judet.getCod());
        List<GeometrieUtil.Punct> poligon = GeometrieUtil.parseazaPoligon(req.getPoligonGeojson());
        Utilizator autor = utilizatorCurent.obtineOptional().orElse(null);

        Incident salvat = incidente.save(new Incident(
                req.getTip(), req.getNume(), req.getDescriere(), judet, req.getPoligonGeojson(), autor));

        List<StatusCerere> statusuriActive = Arrays.stream(StatusCerere.values())
                .filter(StatusCerere::esteActiva)
                .toList();
        List<CerereAjutor> candidate = cereri.findByJudetCodAndIncidentIsNullAndStatusIn(judet.getCod(), statusuriActive);
        int atasate = 0;
        for (CerereAjutor cerere : candidate) {
            if (GeometrieUtil.punctInPoligon(cerere.getLatitudine(), cerere.getLongitudine(), poligon)) {
                cerere.setIncident(salvat);
                atasate++;
            }
        }

        audit.inregistreaza(TipActiune.CREARE_INCIDENT, "Incident", salvat.getId(),
                detalii("tip", salvat.getTip(), "nume", salvat.getNume(),
                        "judet", judet.getCod(), "cereriAtasateAutomat", atasate));
        return IncidentDto.din(salvat, atasate);
    }

    @Transactional
    public IncidentDto inchide(Long id) {
        Incident incident = gasesteCuAcces(id);
        if (incident.getStare() == StareIncident.INCHIS) {
            throw new TranzitieInvalidaException("Incidentul „" + incident.getNume() + "” este deja închis.");
        }
        incident.inchide(LocalDateTime.now());
        audit.inregistreaza(TipActiune.INCHIDERE_INCIDENT, "Incident", incident.getId(),
                detalii("nume", incident.getNume(), "judet", incident.getJudet().getCod()));
        return IncidentDto.din(incident, cereri.countByIncidentId(incident.getId()));
    }

    /** Atașare manuală a unei cereri la incident (din același județ). */
    @Transactional
    public void ataseazaCerere(Long incidentId, Long cerereId) {
        Incident incident = gasesteCuAcces(incidentId);
        CerereAjutor cerere = cereri.findById(cerereId)
                .orElseThrow(() -> new ResursaInexistentaException("Cerere", cerereId));
        scoping.verificaAccesJudet(cerere.getJudet().getCod());
        cerere.setIncident(incident);
    }

    /** Detașare manuală a unei cereri de la incident. */
    @Transactional
    public void detaseazaCerere(Long incidentId, Long cerereId) {
        gasesteCuAcces(incidentId);
        CerereAjutor cerere = cereri.findById(cerereId)
                .orElseThrow(() -> new ResursaInexistentaException("Cerere", cerereId));
        scoping.verificaAccesJudet(cerere.getJudet().getCod());
        if (cerere.getIncident() != null && cerere.getIncident().getId().equals(incidentId)) {
            cerere.setIncident(null);
        }
    }

    /**
     * Caută cel mai recent incident ACTIV din județ care conține punctul (lat, lon).
     * Folosit de CerereService la crearea unei cereri noi de către cetățean.
     */
    @Transactional(readOnly = true)
    public Incident gasesteIncidentActivPentruPunct(String judetCod, double lat, double lon) {
        List<Incident> active = incidente.findByJudetCodAndStareOrderByInceputDesc(
                judetCod.toUpperCase(Locale.ROOT), StareIncident.ACTIV);
        for (Incident incident : active) {
            try {
                if (GeometrieUtil.punctInPoligon(lat, lon, incident.getPoligonGeojson())) {
                    return incident;
                }
            } catch (RuntimeException ignored) {
                // Poligon corupt în date istorice: nu blocăm trimiterea cererii cetățeanului.
            }
        }
        return null;
    }

    @Transactional(readOnly = true)
    public List<ZonaHartaDto> listeazaZone(Long incidentId) {
        gasesteCuAcces(incidentId);
        return zone.findByIncidentIdOrderByCreataLaDesc(incidentId).stream()
                .map(ZonaHartaDto::din)
                .toList();
    }

    @Transactional
    public ZonaHartaDto adaugaZona(Long incidentId, ZonaHartaRequest req) {
        Incident incident = gasesteCuAcces(incidentId);
        boolean permiteLinie = req.getTip() == TipZonaHarta.DRUM_BLOCAT;
        GeometrieUtil.valideazaGeometrieZona(req.getGeometrieGeojson(), permiteLinie);

        ZonaHarta salvata = zone.save(new ZonaHarta(
                req.getTip(), req.getNume(), req.getDescriere(), req.getGeometrieGeojson(), incident));
        audit.inregistreaza(TipActiune.GESTIONARE_ZONA_HARTA, "ZonaHarta", salvata.getId(),
                detalii("operatie", "CREARE", "incidentId", incidentId,
                        "tip", salvata.getTip(), "nume", salvata.getNume()));
        return ZonaHartaDto.din(salvata);
    }

    @Transactional
    public void stergeZona(Long zonaId) {
        ZonaHarta zona = zone.findCuIncidentById(zonaId)
                .orElseThrow(() -> new ResursaInexistentaException("Zonă hartă", zonaId));
        scoping.verificaAccesJudet(zona.getIncident().getJudet().getCod());
        Long incidentId = zona.getIncident().getId();
        String nume = zona.getNume();
        zone.delete(zona);
        audit.inregistreaza(TipActiune.GESTIONARE_ZONA_HARTA, "ZonaHarta", zonaId,
                detalii("operatie", "STERGERE", "incidentId", incidentId, "nume", nume));
    }

    /**
     * Detectează „Zonele tăcute”: localități din poligonul incidentului din care nu a venit
     * nicio cerere în ultimele {@code ore} ore (implicit pragul din ConfigurareIncident).
     */
    @Transactional(readOnly = true)
    public List<ZonaTacutaDto> zoneTacute(Long incidentId, Integer ore) {
        Incident incident = gasesteCuAcces(incidentId);
        int pragImplicit = configurari.pentruTip(incident.getTip()).pragOreZonaTacuta();
        int oreEfective = ore == null ? pragImplicit : Math.clamp(ore, 1, 168);

        List<GeometrieUtil.Punct> poligon = GeometrieUtil.parseazaPoligon(incident.getPoligonGeojson());
        List<Localitate> inAriaIncidentului = localitati.findByJudetCodOrderByNumeAsc(incident.getJudet().getCod())
                .stream()
                .filter(loc -> GeometrieUtil.punctInPoligon(loc.getLatitudine(), loc.getLongitudine(), poligon))
                .toList();

        if (inAriaIncidentului.isEmpty()) {
            return List.of();
        }

        LocalDateTime pragTimp = LocalDateTime.now().minusHours(oreEfective);
        List<CerereAjutor> recente = cereri.findByJudetCodAndDataCreareGreaterThanEqual(
                incident.getJudet().getCod(), pragTimp);

        return inAriaIncidentului.stream()
                .filter(loc -> !areSemnalRecent(loc, recente))
                .sorted(Comparator.comparingInt(Localitate::getPopulatie).reversed())
                .map(loc -> new ZonaTacutaDto(
                        loc.getId(),
                        loc.getNume(),
                        incident.getJudet().getCod(),
                        loc.getLatitudine(),
                        loc.getLongitudine(),
                        loc.getPopulatie(),
                        oreEfective,
                        "Din " + loc.getNume() + " nu a venit niciun semnal de " + oreEfective
                                + (oreEfective == 1 ? " oră" : " ore")
                                + ". Trimitem o echipă în recunoaștere?"))
                .toList();
    }

    private Incident gasesteCuAcces(Long id) {
        Incident incident = incidente.findCuDetaliiById(id)
                .orElseThrow(() -> new ResursaInexistentaException("Incident", id));
        scoping.verificaAccesJudet(incident.getJudet().getCod());
        return incident;
    }

    private static boolean areSemnalRecent(Localitate localitate, List<CerereAjutor> recente) {
        String numeNormalizat = faraDiacritice(localitate.getNume());
        for (CerereAjutor cerere : recente) {
            double distanta = GeoUtil.distantaKm(
                    localitate.getLatitudine(), localitate.getLongitudine(),
                    cerere.getLatitudine(), cerere.getLongitudine());
            if (distanta <= RAZA_LOCALITATE_KM) {
                return true;
            }
            if (cerere.getAdresa() != null && faraDiacritice(cerere.getAdresa()).contains(numeNormalizat)) {
                return true;
            }
        }
        return false;
    }

    private static String faraDiacritice(String text) {
        if (text == null) {
            return "";
        }
        String norm = Normalizer.normalize(text, Normalizer.Form.NFD);
        return norm.replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
