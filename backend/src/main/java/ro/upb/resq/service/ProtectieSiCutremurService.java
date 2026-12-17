package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.EvaluareCladire;
import ro.upb.resq.model.entity.Incident;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.MarcajSiguranta;
import ro.upb.resq.model.entity.PersoanaDisparuta;
import ro.upb.resq.model.entity.PersoanaVulnerabila;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.Vehicul;
import ro.upb.resq.model.enums.StareCladire;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.model.enums.TipCerere;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.EvaluareCladireRepository;
import ro.upb.resq.repository.IncidentRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.MarcajSigurantaRepository;
import ro.upb.resq.repository.PersoanaDisparutaRepository;
import ro.upb.resq.repository.PersoanaVulnerabilaRepository;
import ro.upb.resq.repository.VehiculRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.LocalDateTime;
import java.util.List;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Fluxuri de protecție și cutremur (Etapa 6):
 * „Sunt în siguranță”, persoane dispărute (acces controlat), evaluarea clădirilor (INGINER),
 * registrul persoanelor vulnerabile (GDPR) și transportul la evacuare (vehicule + potrivire).
 */
@Service
public class ProtectieSiCutremurService {

    public record MarcajDto(Long id, String nume, String localitate, String judetCod, String mesaj, LocalDateTime creatLa) {}
    public record MarcajRequest(String nume, String localitate, String judetCod, String mesaj, Long incidentId) {}

    public record DisparutDto(Long id, String numeComplet, Integer varsta, String ultimaLocatie,
                              String semnalmente, String contactApartinator, String stare,
                              String judetCod, LocalDateTime raportataLa, LocalDateTime gasitaLa) {}
    public record DisparutRequest(String numeComplet, Integer varsta, String ultimaLocatie,
                                  String semnalmente, String contactApartinator, String judetCod, Long incidentId) {}

    public record EvaluareCladireDto(Long id, String adresa, double latitudine, double longitudine,
                                     String judetCod, Long adapostId, String adapostNume,
                                     StareCladire stare, String observatii, String inginerNume,
                                     LocalDateTime evaluataLa) {}
    public record EvaluareCladireRequest(String adresa, Double latitudine, Double longitudine,
                                         String judetCod, Long adapostId, StareCladire stare, String observatii) {}

    public record VulnerabilDto(Long id, String nume, String adresa, String telefon, String nevoiSpeciale,
                                double latitudine, double longitudine, String judetCod,
                                boolean contactata, LocalDateTime contactataLa) {}
    public record VulnerabilRequest(String nume, String adresa, String telefon, String nevoiSpeciale,
                                    Double latitudine, Double longitudine, String judetCod, Boolean consimtamantGdpr) {}

    public record VehiculDto(Long id, String indicativ, String tipVehicul, String soferNume, String soferTelefon,
                             int locuriTotale, int locuriOcupate, int locuriLibere,
                             boolean accesibilDizabilitati, boolean acceptaAnimale, boolean disponibil,
                             String judetCod, LocalDateTime actualizatLa) {}
    public record VehiculRequest(String indicativ, String tipVehicul, String soferNume, String soferTelefon,
                                 Integer locuriTotale, boolean accesibilDizabilitati, boolean acceptaAnimale,
                                 String judetCod) {}
    public record PotrivireEvacuareDto(Long cerereId, String codUrmarire, String adresa, int nrPersoane,
                                       boolean areVulnerabili, Long vehiculId, String vehiculIndicativ,
                                       int locuriLibere) {}

    private final MarcajSigurantaRepository marcaje;
    private final PersoanaDisparutaRepository disparuti;
    private final EvaluareCladireRepository evaluari;
    private final PersoanaVulnerabilaRepository vulnerabili;
    private final VehiculRepository vehicule;
    private final JudetRepository judete;
    private final IncidentRepository incidente;
    private final AdapostRepository adaposturi;
    private final CerereAjutorRepository cereri;
    private final UtilizatorCurent utilizatorCurent;
    private final AuditService audit;

    public ProtectieSiCutremurService(MarcajSigurantaRepository marcaje, PersoanaDisparutaRepository disparuti,
                                      EvaluareCladireRepository evaluari, PersoanaVulnerabilaRepository vulnerabili,
                                      VehiculRepository vehicule, JudetRepository judete,
                                      IncidentRepository incidente, AdapostRepository adaposturi,
                                      CerereAjutorRepository cereri, UtilizatorCurent utilizatorCurent,
                                      AuditService audit) {
        this.marcaje = marcaje;
        this.disparuti = disparuti;
        this.evaluari = evaluari;
        this.vulnerabili = vulnerabili;
        this.vehicule = vehicule;
        this.judete = judete;
        this.incidente = incidente;
        this.adaposturi = adaposturi;
        this.cereri = cereri;
        this.utilizatorCurent = utilizatorCurent;
        this.audit = audit;
    }

    // ---- 1. Marcaj public „Sunt în siguranță” ----

    @Transactional(readOnly = true)
    public List<MarcajDto> listeazaMarcaje(String q) {
        List<MarcajSiguranta> lista = (q == null || q.isBlank()) ? marcaje.gasesteToate() : marcaje.cauta(q.trim());
        return lista.stream().limit(100)
                .map(m -> new MarcajDto(m.getId(), m.getNume(), m.getLocalitate(),
                        m.getJudet().getCod(), m.getMesaj(), m.getCreatLa()))
                .toList();
    }

    @Transactional
    public MarcajDto adaugaMarcaj(MarcajRequest req) {
        if (req == null || blank(req.nume()) || blank(req.localitate()) || blank(req.judetCod()) || blank(req.mesaj())) {
            throw new ValidationException("Numele, localitatea, județul și mesajul sunt obligatorii.");
        }
        Judet j = judet(req.judetCod());
        Incident inc = req.incidentId() == null ? null : incidente.findById(req.incidentId()).orElse(null);
        MarcajSiguranta m = marcaje.save(new MarcajSiguranta(
                req.nume().trim(), req.localitate().trim(), j, req.mesaj().trim(), inc));
        return new MarcajDto(m.getId(), m.getNume(), m.getLocalitate(), j.getCod(), m.getMesaj(), m.getCreatLa());
    }

    // ---- 2. Persoane dispărute (acces controlat) ----

    @Transactional(readOnly = true)
    public List<DisparutDto> listeazaDisparuti() {
        return disparuti.gasesteToate().stream()
                .map(p -> new DisparutDto(p.getId(), p.getNumeComplet(), p.getVarsta(), p.getUltimaLocatie(),
                        p.getSemnalmente(), p.getContactApartinator(), p.getStare(),
                        p.getJudet().getCod(), p.getRaportataLa(), p.getGasitaLa()))
                .toList();
    }

    @Transactional
    public DisparutDto raporteazaDisparut(DisparutRequest req) {
        if (req == null || blank(req.numeComplet()) || blank(req.ultimaLocatie())
                || blank(req.contactApartinator()) || blank(req.judetCod())) {
            throw new ValidationException("Numele complet, ultima locație, contactul și județul sunt obligatorii.");
        }
        Judet j = judet(req.judetCod());
        Incident inc = req.incidentId() == null ? null : incidente.findById(req.incidentId()).orElse(null);
        PersoanaDisparuta p = disparuti.save(new PersoanaDisparuta(
                req.numeComplet().trim(), req.varsta(), req.ultimaLocatie().trim(),
                req.semnalmente() == null ? null : req.semnalmente().trim(),
                req.contactApartinator().trim(), j, inc));
        return new DisparutDto(p.getId(), p.getNumeComplet(), p.getVarsta(), p.getUltimaLocatie(),
                p.getSemnalmente(), p.getContactApartinator(), p.getStare(),
                j.getCod(), p.getRaportataLa(), p.getGasitaLa());
    }

    @Transactional
    public DisparutDto marcheazaGasit(Long id) {
        PersoanaDisparuta p = disparuti.findById(id)
                .orElseThrow(() -> new ResursaInexistentaException("Persoană dispărută inexistentă: " + id));
        p.marcheazaGasita(utilizatorCurent.obtine());
        return new DisparutDto(p.getId(), p.getNumeComplet(), p.getVarsta(), p.getUltimaLocatie(),
                p.getSemnalmente(), p.getContactApartinator(), p.getStare(),
                p.getJudet().getCod(), p.getRaportataLa(), p.getGasitaLa());
    }

    // ---- 3. Evaluarea clădirilor (rol INGINER) ----

    @Transactional(readOnly = true)
    public List<EvaluareCladireDto> listeazaEvaluariCladiri() {
        return evaluari.gasesteToate().stream()
                .map(e -> new EvaluareCladireDto(e.getId(), e.getAdresa(), e.getLatitudine(), e.getLongitudine(),
                        e.getJudet().getCod(),
                        e.getAdapost() == null ? null : e.getAdapost().getId(),
                        e.getAdapost() == null ? null : e.getAdapost().getNume(),
                        e.getStare(), e.getObservatii(), e.getInginer().getNume(), e.getEvaluataLa()))
                .toList();
    }

    @Transactional
    public EvaluareCladireDto evalueazaCladire(EvaluareCladireRequest req) {
        if (req == null || blank(req.adresa()) || req.latitudine() == null || req.longitudine() == null
                || blank(req.judetCod()) || req.stare() == null || blank(req.observatii())) {
            throw new ValidationException("Adresa, coordonatele, județul, starea și observațiile sunt obligatorii.");
        }
        Utilizator inginer = utilizatorCurent.obtine();
        Judet j = judet(req.judetCod());
        Adapost adapost = null;
        if (req.adapostId() != null) {
            adapost = adaposturi.findById(req.adapostId())
                    .orElseThrow(() -> new ResursaInexistentaException("Adăpost inexistent: " + req.adapostId()));
            // Adăposturile primesc cazări doar dacă evaluarea structurală este SIGURA.
            adapost.setStareCladire(req.stare());
        }
        EvaluareCladire salvata = evaluari.save(new EvaluareCladire(
                req.adresa().trim(), req.latitudine(), req.longitudine(), j,
                adapost, req.stare(), req.observatii().trim(), inginer));
        audit.inregistreaza(TipActiune.EVALUARE_CLADIRE, "EvaluareCladire", salvata.getId(),
                detalii("stare", req.stare().name(), "adresa", salvata.getAdresa(),
                        "adapostId", adapost == null ? null : adapost.getId()));
        return new EvaluareCladireDto(salvata.getId(), salvata.getAdresa(), salvata.getLatitudine(),
                salvata.getLongitudine(), j.getCod(),
                adapost == null ? null : adapost.getId(),
                adapost == null ? null : adapost.getNume(),
                salvata.getStare(), salvata.getObservatii(), inginer.getNume(), salvata.getEvaluataLa());
    }

    // ---- 4. Registrul persoanelor vulnerabile (cu consimțământ GDPR) ----

    @Transactional(readOnly = true)
    public List<VulnerabilDto> listeazaVulnerabili(String judetCod) {
        return vulnerabili.gasesteToate().stream()
                .filter(p -> judetCod == null || judetCod.isBlank()
                        || p.getJudet().getCod().equalsIgnoreCase(judetCod.trim()))
                .map(p -> new VulnerabilDto(p.getId(), p.getNume(), p.getAdresa(), p.getTelefon(),
                        p.getNevoiSpeciale(), p.getLatitudine(), p.getLongitudine(),
                        p.getJudet().getCod(), p.isContactata(), p.getContactataLa()))
                .toList();
    }

    @Transactional
    public VulnerabilDto inscrieVulnerabil(VulnerabilRequest req) {
        if (req == null || !Boolean.TRUE.equals(req.consimtamantGdpr())) {
            throw new ValidationException("Consimțământul explicit GDPR este obligatoriu pentru registrul persoanelor vulnerabile.");
        }
        if (blank(req.nume()) || blank(req.adresa()) || blank(req.telefon()) || blank(req.nevoiSpeciale())
                || req.latitudine() == null || req.longitudine() == null || blank(req.judetCod())) {
            throw new ValidationException("Toate câmpurile de contact, nevoi speciale, județ și locație sunt obligatorii.");
        }
        Judet j = judet(req.judetCod());
        PersoanaVulnerabila p = vulnerabili.save(new PersoanaVulnerabila(
                req.nume().trim(), req.adresa().trim(), req.telefon().trim(), req.nevoiSpeciale().trim(),
                req.latitudine(), req.longitudine(), j));
        return new VulnerabilDto(p.getId(), p.getNume(), p.getAdresa(), p.getTelefon(), p.getNevoiSpeciale(),
                p.getLatitudine(), p.getLongitudine(), j.getCod(), p.isContactata(), p.getContactataLa());
    }

    @Transactional
    public VulnerabilDto marcheazaContactat(Long id) {
        PersoanaVulnerabila p = vulnerabili.findById(id)
                .orElseThrow(() -> new ResursaInexistentaException("Persoană vulnerabilă inexistentă: " + id));
        Utilizator op = utilizatorCurent.obtine();
        p.marcheazaContactata(op);
        audit.inregistreaza(TipActiune.CONTACTARE_VULNERABIL, "PersoanaVulnerabila", id,
                detalii("judet", p.getJudet().getCod(), "operator", op.getNume()));
        return new VulnerabilDto(p.getId(), p.getNume(), p.getAdresa(), p.getTelefon(), p.getNevoiSpeciale(),
                p.getLatitudine(), p.getLongitudine(), p.getJudet().getCod(), p.isContactata(), p.getContactataLa());
    }

    // ---- 5. Transport la evacuare ----

    @Transactional(readOnly = true)
    public List<VehiculDto> listeazaVehicule() {
        return vehicule.gasesteToate().stream().map(this::toDto).toList();
    }

    @Transactional
    public VehiculDto adaugaVehicul(VehiculRequest req) {
        if (req == null || blank(req.indicativ()) || blank(req.tipVehicul()) || blank(req.soferNume())
                || blank(req.soferTelefon()) || req.locuriTotale() == null || req.locuriTotale() < 1
                || blank(req.judetCod())) {
            throw new ValidationException("Indicativul, tipul, șoferul, locurile și județul sunt obligatorii.");
        }
        Vehicul salvat = vehicule.save(new Vehicul(
                req.indicativ().trim(), req.tipVehicul().trim(), req.soferNume().trim(), req.soferTelefon().trim(),
                req.locuriTotale(), req.accesibilDizabilitati(), req.acceptaAnimale(), judet(req.judetCod())));
        return toDto(salvat);
    }

    @Transactional
    public VehiculDto actualizeazaOcupareVehicul(Long id, int locuriOcupate, Boolean disponibil) {
        Vehicul v = vehicule.findById(id)
                .orElseThrow(() -> new ResursaInexistentaException("Vehicul inexistent: " + id));
        v.setLocuriOcupate(locuriOcupate);
        if (disponibil != null) v.setDisponibil(disponibil);
        return toDto(v);
    }

    /** Potrivește cererile active de EVACUARE cu vehiculele disponibile din același județ. */
    @Transactional(readOnly = true)
    public List<PotrivireEvacuareDto> potrivesteEvacuari(String judetCod) {
        List<CerereAjutor> evacuari = cereri.findAll().stream()
                .filter(c -> c.getStatus() == StatusCerere.NOUA && c.getTipCerere() == TipCerere.EVACUARE)
                .filter(c -> judetCod == null || judetCod.isBlank()
                        || c.getJudet().getCod().equalsIgnoreCase(judetCod.trim()))
                .toList();
        return evacuari.stream().map(c -> {
            List<Vehicul> disp = vehicule.gasesteDisponibileDinJudet(c.getJudet().getCod());
            Vehicul ales = disp.stream()
                    .filter(v -> v.locuriLibere() >= c.getNrPersoane())
                    .filter(v -> !c.isAreVulnerabili() || v.isAccesibilDizabilitati())
                    .findFirst()
                    .orElseGet(() -> disp.stream().filter(v -> v.locuriLibere() > 0).findFirst().orElse(null));
            return new PotrivireEvacuareDto(c.getId(), c.getCodUrmarire(), c.getAdresa(),
                    c.getNrPersoane(), c.isAreVulnerabili(),
                    ales == null ? null : ales.getId(),
                    ales == null ? "Fără vehicul disponibil" : ales.getIndicativ(),
                    ales == null ? 0 : ales.locuriLibere());
        }).toList();
    }

    private VehiculDto toDto(Vehicul v) {
        return new VehiculDto(v.getId(), v.getIndicativ(), v.getTipVehicul(), v.getSoferNume(), v.getSoferTelefon(),
                v.getLocuriTotale(), v.getLocuriOcupate(), v.locuriLibere(),
                v.isAccesibilDizabilitati(), v.isAcceptaAnimale(), v.isDisponibil(),
                v.getJudet().getCod(), v.getActualizatLa());
    }

    private Judet judet(String cod) {
        return judete.findByCodIgnoreCase(cod.trim())
                .orElseThrow(() -> new ResursaInexistentaException("Județ inexistent: " + cod));
    }

    private boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
