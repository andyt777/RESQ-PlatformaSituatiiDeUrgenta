package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.entity.AcoperireZona;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Localitate;
import ro.upb.resq.model.entity.OrganizatiePartener;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.entity.RevendicareCerere;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.StareRevendicare;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.model.enums.TipCerere;
import ro.upb.resq.repository.AcoperireZonaRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.LocalitateRepository;
import ro.upb.resq.repository.OrganizatiePartenerRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.repository.RevendicareCerereRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * 3W (Cine face Ce și Unde) pentru organizațiile partenere ONG / ISU și revendicarea cererilor
 * cu confidențialitate progresivă (adresă aproximativă până la revendicarea auditată).
 */
@Service
public class Partener3WService {

    /** O revendicare neîncepută expiră automat după 2 ore. */
    public static final int ORE_EXPIRARE_REVENDICARE = 2;

    public record AcoperireDto(Long id, Long organizatieId, String organizatieNume, String organizatieTip,
                               Long localitateId, String localitateNume, String judetCod,
                               double latitudine, double longitudine,
                               Long resursaId, String resursaNume,
                               LocalDate dataStart, LocalDate dataSfarsit, String detalii) {}
    public record AcoperireRequest(Long localitateId, Long resursaId,
                                   LocalDate dataStart, LocalDate dataSfarsit, String detalii) {}

    public record Avertizare3WDto(String tip, String mesaj, String judetCod, String localitateNume) {}

    /**
     * Cerere expusă unui partener ONG:
     * - dacă `revendicataDeMine` este false: adresa exactă și contactul sunt ascunse (`zonaAproximativa`, coordonate rotunjite).
     * - dacă `revendicataDeMine` este true: adresa exactă și contactul se deblochează.
     */
    public record CererePartenerDto(Long cerereId, String codUrmarire, TipCerere tipCerere,
                                    NivelUrgenta nivelUrgenta, int nrPersoane, String judetCod,
                                    String zonaAproximativa, double latitudine, double longitudine,
                                    boolean revendicata, boolean revendicataDeMine,
                                    Long revendicareId, String revendicataDeOrganizatie,
                                    LocalDateTime expiraLa,
                                    String adresaExacta, String contactRaportor, String descriere) {}

    public record RevendicareDto(Long id, Long cerereId, String codUrmarire, String judetCod,
                                 Long organizatieId, String organizatieNume, String utilizatorNume,
                                 StareRevendicare stare, LocalDateTime revendicataLa,
                                 LocalDateTime expiraLa, String motivAnulare) {}

    private final OrganizatiePartenerRepository organizatii;
    private final AcoperireZonaRepository acoperiri;
    private final RevendicareCerereRepository revendicari;
    private final LocalitateRepository localitati;
    private final ResursaRepository resurse;
    private final CerereAjutorRepository cereri;
    private final UtilizatorCurent utilizatorCurent;
    private final AuditService audit;
    private final Clock clock;

    public Partener3WService(OrganizatiePartenerRepository organizatii, AcoperireZonaRepository acoperiri,
                             RevendicareCerereRepository revendicari, LocalitateRepository localitati,
                             ResursaRepository resurse, CerereAjutorRepository cereri,
                             UtilizatorCurent utilizatorCurent, AuditService audit, Clock clock) {
        this.organizatii = organizatii;
        this.acoperiri = acoperiri;
        this.revendicari = revendicari;
        this.localitati = localitati;
        this.resurse = resurse;
        this.cereri = cereri;
        this.utilizatorCurent = utilizatorCurent;
        this.audit = audit;
        this.clock = clock;
    }

    public record LocalitateScurtDto(Long id, String nume, String judetCod, double latitudine, double longitudine) {}

    @Transactional(readOnly = true)
    public List<LocalitateScurtDto> listeazaLocalitati(String judetCod) {
        return localitati.findAll().stream()
                .filter(l -> judetCod == null || judetCod.isBlank()
                        || l.getJudet().getCod().equalsIgnoreCase(judetCod.trim()))
                .map(l -> new LocalitateScurtDto(l.getId(), l.getNume(), l.getJudet().getCod(),
                        l.getLatitudine(), l.getLongitudine()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AcoperireDto> listeazaAcoperiri(String judetCod) {
        return acoperiri.gasesteToate().stream()
                .filter(a -> judetCod == null || judetCod.isBlank()
                        || a.getLocalitate().getJudet().getCod().equalsIgnoreCase(judetCod.trim()))
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public AcoperireDto adaugaAcoperire(AcoperireRequest req) {
        if (req == null || req.localitateId() == null || req.resursaId() == null
                || req.dataStart() == null || req.dataSfarsit() == null) {
            throw new ValidationException("Localitatea, resursa și perioada sunt obligatorii.");
        }
        if (req.dataSfarsit().isBefore(req.dataStart())) {
            throw new ValidationException("Data de sfârșit nu poate fi înaintea datei de început.");
        }
        OrganizatiePartener org = organizatiaCurenta();
        Localitate loc = localitati.findById(req.localitateId())
                .orElseThrow(() -> new ResursaInexistentaException("Localitate inexistentă: " + req.localitateId()));
        Resursa res = resurse.findById(req.resursaId())
                .orElseThrow(() -> new ResursaInexistentaException("Resursă inexistentă: " + req.resursaId()));
        AcoperireZona salvata = acoperiri.save(new AcoperireZona(
                org, loc, res, req.dataStart(), req.dataSfarsit(),
                req.detalii() == null ? null : req.detalii().trim()));
        return toDto(salvata);
    }

    /**
     * Detectează suprapunerile 3W („Două organizații duc apă în satul X”) și localitățile neacoperite
     * din județele unde există deja acoperire 3W.
     */
    @Transactional(readOnly = true)
    public List<Avertizare3WDto> analizeazaSuprapuneriSiLacune(String judetCod) {
        LocalDate azi = LocalDate.now(clock);
        List<AcoperireZona> active = acoperiri.gasesteToate().stream()
                .filter(a -> !a.getDataSfarsit().isBefore(azi))
                .filter(a -> judetCod == null || judetCod.isBlank()
                        || a.getLocalitate().getJudet().getCod().equalsIgnoreCase(judetCod.trim()))
                .toList();

        Map<String, List<AcoperireZona>> grup = new HashMap<>();
        Set<Long> localitatiAcoperite = new HashSet<>();
        Set<String> judeteCuActivitate = new HashSet<>();
        for (AcoperireZona a : active) {
            String cheie = a.getLocalitate().getId() + "|" + a.getResursa().getId();
            grup.computeIfAbsent(cheie, k -> new ArrayList<>()).add(a);
            localitatiAcoperite.add(a.getLocalitate().getId());
            judeteCuActivitate.add(a.getLocalitate().getJudet().getCod());
        }

        List<Avertizare3WDto> avertizari = new ArrayList<>();
        for (List<AcoperireZona> lista : grup.values()) {
            long orgDistincte = lista.stream().map(a -> a.getOrganizatie().getId()).distinct().count();
            if (orgDistincte >= 2) {
                AcoperireZona prima = lista.get(0);
                String numeOrg = lista.stream().map(a -> a.getOrganizatie().getNume()).distinct()
                        .reduce((x, y) -> x + " și " + y).orElse("");
                avertizari.add(new Avertizare3WDto(
                        "SUPRAPUNERE",
                        orgDistincte + " organizații (" + numeOrg + ") duc "
                                + prima.getResursa().getNume().toLowerCase() + " în "
                                + prima.getLocalitate().getNume() + " (" + prima.getLocalitate().getJudet().getCod() + ").",
                        prima.getLocalitate().getJudet().getCod(),
                        prima.getLocalitate().getNume()));
            }
        }
        // Localități din județele active fără nicio acoperire 3W curentă
        for (Localitate loc : localitati.findAll()) {
            String codJ = loc.getJudet().getCod();
            if ((judetCod != null && !judetCod.isBlank() && !codJ.equalsIgnoreCase(judetCod.trim()))
                    || (!judeteCuActivitate.isEmpty() && !judeteCuActivitate.contains(codJ))) {
                continue;
            }
            if (!localitatiAcoperite.contains(loc.getId())) {
                avertizari.add(new Avertizare3WDto(
                        "NEACOPERIT",
                        "Localitatea " + loc.getNume() + " (" + codJ + ") nu are nicio organizație parteneră alocată în 3W.",
                        codJ,
                        loc.getNume()));
            }
        }
        return avertizari;
    }

    /**
     * Vederea partenerului ONG asupra cererilor active: confidențialitate progresivă —
     * adresa exactă și contactul sunt ascunse până la revendicarea cererii.
     */
    @Transactional(readOnly = true)
    public List<CererePartenerDto> listeazaCereriPentruPartener(String judetCod) {
        Utilizator u = utilizatorCurent.obtine();
        OrganizatiePartener orgMea = organizatii.findByUtilizatorId(u.getId()).orElse(null);
        List<StareRevendicare> stariActive = List.of(StareRevendicare.ACTIVA, StareRevendicare.IN_DESFASURARE);
        return cereri.findAll().stream()
                .filter(c -> c.getStatus() == StatusCerere.NOUA)
                .filter(c -> judetCod == null || judetCod.isBlank()
                        || c.getJudet().getCod().equalsIgnoreCase(judetCod.trim()))
                .map(c -> {
                    Optional<RevendicareCerere> revOpt = revendicari.findFirstByCerereIdAndStareIn(c.getId(), stariActive);
                    boolean revendicata = revOpt.isPresent();
                    boolean deMine = revOpt.isPresent() && (
                            (orgMea != null && revOpt.get().getOrganizatie().getId().equals(orgMea.getId()))
                                    || u.getRol() == Rol.COORDONATOR || u.getRol() == Rol.ADMIN);
                    double latAprox = Math.round(c.getLatitudine() * 100.0) / 100.0;
                    double lonAprox = Math.round(c.getLongitudine() * 100.0) / 100.0;
                    return new CererePartenerDto(
                            c.getId(), c.getCodUrmarire(), c.getTipCerere(), c.getNivelUrgenta(),
                            c.getNrPersoane(), c.getJudet().getCod(),
                            "Zonă aproximativă — jud. " + c.getJudet().getNume() + " (~" + latAprox + ", " + lonAprox + ")",
                            deMine ? c.getLatitudine() : latAprox,
                            deMine ? c.getLongitudine() : lonAprox,
                            revendicata, deMine,
                            revOpt.map(RevendicareCerere::getId).orElse(null),
                            revOpt.map(r -> r.getOrganizatie().getNume()).orElse(null),
                            revOpt.map(RevendicareCerere::getExpiraLa).orElse(null),
                            deMine ? c.getAdresa() : null,
                            deMine ? c.getRaportorContact() : null,
                            c.getDescriere());
                })
                .toList();
    }

    @Transactional
    public RevendicareDto revendicaCerere(Long cerereId) {
        CerereAjutor cerere = cereri.findById(cerereId)
                .orElseThrow(() -> new ResursaInexistentaException("Cerere inexistentă: " + cerereId));
        if (cerere.getStatus() != StatusCerere.NOUA) {
            throw new ValidationException("Doar cererile cu status NOUA pot fi revendicate.");
        }
        List<StareRevendicare> active = List.of(StareRevendicare.ACTIVA, StareRevendicare.IN_DESFASURARE);
        if (revendicari.findFirstByCerereIdAndStareIn(cerereId, active).isPresent()) {
            throw new ValidationException("Cererea este deja revendicată activ de o altă organizație.");
        }
        OrganizatiePartener org = organizatiaCurenta();
        Utilizator u = utilizatorCurent.obtine();
        LocalDateTime acum = LocalDateTime.now(clock);
        RevendicareCerere r = revendicari.save(new RevendicareCerere(
                cerere, org, u, acum, acum.plusHours(ORE_EXPIRARE_REVENDICARE)));
        audit.inregistreaza(TipActiune.REVENDICARE_CERERE, "RevendicareCerere", r.getId(),
                detalii("cerereId", cerereId, "organizatie", org.getNume(), "accesDateDeblocat", true));
        return toRevDto(r);
    }

    @Transactional
    public RevendicareDto anuleazaRevendicare(Long revendicareId, String motiv) {
        RevendicareCerere r = revendicari.findById(revendicareId)
                .orElseThrow(() -> new ResursaInexistentaException("Revendicare inexistentă: " + revendicareId));
        Utilizator u = utilizatorCurent.obtine();
        if (u.getRol() == Rol.PARTENER && !r.getUtilizator().getId().equals(u.getId())) {
            throw new AccessDeniedException("Poți anula doar propriile revendicări.");
        }
        r.setStare(StareRevendicare.ANULATA);
        r.setMotivAnulare(motiv == null || motiv.isBlank() ? "Anulată de coordonator" : motiv.trim());
        audit.inregistreaza(TipActiune.ANULARE_REVENDICARE, "RevendicareCerere", r.getId(),
                detalii("cerereId", r.getCerere().getId(), "motiv", r.getMotivAnulare()));
        return toRevDto(r);
    }

    @Transactional(readOnly = true)
    public List<RevendicareDto> listeazaRevendicari() {
        return revendicari.gasesteToate().stream().map(this::toRevDto).toList();
    }

    /** Expiră automat revendicările neîncepute după termen (protejat cu ShedLock). */
    @Scheduled(fixedDelay = 300_000L, initialDelay = 60_000L)
    @SchedulerLock(name = "expirareRevendicariParteneri", lockAtLeastFor = "PT30S", lockAtMostFor = "PT4M")
    @Transactional
    public void ruleazaExpirareRevendicari() {
        expiraRevendicariVechi();
    }

    @Transactional
    public int expiraRevendicariVechi() {
        List<RevendicareCerere> expirate = revendicari.gasesteExpirate(LocalDateTime.now(clock));
        for (RevendicareCerere r : expirate) {
            r.setStare(StareRevendicare.EXPIRATA);
        }
        return expirate.size();
    }

    private OrganizatiePartener organizatiaCurenta() {
        Utilizator u = utilizatorCurent.obtine();
        return organizatii.findByUtilizatorId(u.getId())
                .orElseGet(() -> organizatii.findByActivaTrueOrderByNumeAsc().stream().findFirst()
                        .orElseThrow(() -> new ValidationException("Nu există nicio organizație parteneră configurată.")));
    }

    private AcoperireDto toDto(AcoperireZona a) {
        return new AcoperireDto(a.getId(), a.getOrganizatie().getId(), a.getOrganizatie().getNume(),
                a.getOrganizatie().getTip(), a.getLocalitate().getId(), a.getLocalitate().getNume(),
                a.getLocalitate().getJudet().getCod(), a.getLocalitate().getLatitudine(),
                a.getLocalitate().getLongitudine(), a.getResursa().getId(), a.getResursa().getNume(),
                a.getDataStart(), a.getDataSfarsit(), a.getDetalii());
    }

    private RevendicareDto toRevDto(RevendicareCerere r) {
        return new RevendicareDto(r.getId(), r.getCerere().getId(), r.getCerere().getCodUrmarire(),
                r.getCerere().getJudet().getCod(), r.getOrganizatie().getId(), r.getOrganizatie().getNume(),
                r.getUtilizator().getNume(), r.getStare(), r.getRevendicataLa(), r.getExpiraLa(),
                r.getMotivAnulare());
    }
}
