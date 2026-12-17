package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.dto.CerereCreataDto;
import ro.upb.resq.model.dto.ResursaCerutaRequest;
import ro.upb.resq.model.entity.CentruTermic;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.FacilitateCritica;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.PunctDistributie;
import ro.upb.resq.model.entity.PunctIncarcare;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.entity.Spital;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.StareFacilitate;
import ro.upb.resq.model.enums.StareVerificare;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.model.enums.TipCerere;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.FacilitateCriticaRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.LocalDateTime;
import java.util.List;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Gestiunea facilităților critice (ierarhie JPA FacilitateCritica) și fluxul dedicat spitalelor
 * (actualizare capacitate paturi/ATI și cereri instituționale fără date despre pacienți).
 */
@Service
public class FacilitateCriticaService {

    public record FacilitateDto(
            Long id, String tip, String nume, String adresa, double latitudine, double longitudine,
            String judetCod, String judetNume, int capacitate, int ocupare, String program,
            StareFacilitate stare, String contact, String rezumatSpecific, String descriereHarta,
            Integer paturiTotale, Integer paturiLibere, Integer paturiAtiTotale, Integer paturiAtiLibere,
            String modTermic, Integer prizeDisponibile, Boolean generatorActiv, String resurseDisponibile,
            LocalDateTime actualizatLa) {
        public static FacilitateDto din(FacilitateCritica f) {
            Integer patTot = null, patLib = null, atiTot = null, atiLib = null, prize = null;
            String modTermic = null, resDisp = null;
            Boolean genActiv = null;
            if (f instanceof Spital s) {
                patTot = s.getPaturiTotale();
                patLib = s.getPaturiLibere();
                atiTot = s.getPaturiAtiTotale();
                atiLib = s.getPaturiAtiLibere();
            } else if (f instanceof CentruTermic c) {
                modTermic = c.getModTermic();
            } else if (f instanceof PunctIncarcare i) {
                prize = i.getPrizeDisponibile();
                genActiv = i.isGeneratorActiv();
            } else if (f instanceof PunctDistributie p) {
                resDisp = p.getResurseDisponibile();
            }
            return new FacilitateDto(
                    f.getId(), f.getTip(), f.getNume(), f.getAdresa(), f.getLatitudine(), f.getLongitudine(),
                    f.getJudet().getCod(), f.getJudet().getNume(), f.getCapacitate(), f.getOcupare(),
                    f.getProgram(), f.getStare(), f.getContact(), f.rezumatSpecific(),
                    FacilitateCritica.descriePeHarta(f),
                    patTot, patLib, atiTot, atiLib, modTermic, prize, genActiv, resDisp, f.getActualizatLa());
        }
    }

    public record CreareFacilitateRequest(
            String tip, String nume, String adresa, Double latitudine, Double longitudine,
            String judetCod, Integer capacitate, String program, String contact,
            Integer paturiTotale, Integer paturiLibere, Integer paturiAtiTotale, Integer paturiAtiLibere,
            String modTermic, Integer prizeDisponibile, Boolean generatorActiv, String resurseDisponibile) {}

    public record ActualizareSpitalRequest(
            Integer paturiTotale, Integer paturiLibere, Integer paturiAtiTotale, Integer paturiAtiLibere,
            StareFacilitate stare, String program, String contact) {}

    public record CerereInstitutionalaRequest(
            Long spitalId, String descriere, NivelUrgenta nivelUrgenta,
            List<ResursaCerutaRequest> resurse) {}

    private final FacilitateCriticaRepository facilitati;
    private final JudetRepository judete;
    private final ResursaRepository resurse;
    private final CerereAjutorRepository cereri;
    private final GeneratorCoduri generator;
    private final PasswordEncoder encoder;
    private final UtilizatorCurent utilizatorCurent;
    private final AuditService audit;
    private final EvenimenteSseService sse;

    public FacilitateCriticaService(FacilitateCriticaRepository facilitati, JudetRepository judete,
                                    ResursaRepository resurse, CerereAjutorRepository cereri,
                                    GeneratorCoduri generator, PasswordEncoder encoder,
                                    UtilizatorCurent utilizatorCurent, AuditService audit,
                                    EvenimenteSseService sse) {
        this.facilitati = facilitati;
        this.judete = judete;
        this.resurse = resurse;
        this.cereri = cereri;
        this.generator = generator;
        this.encoder = encoder;
        this.utilizatorCurent = utilizatorCurent;
        this.audit = audit;
        this.sse = sse;
    }

    @Transactional(readOnly = true)
    public List<FacilitateDto> listeaza(String judetCod, String tip) {
        List<FacilitateCritica> lista = (judetCod == null || judetCod.isBlank())
                ? facilitati.gasesteToateCuJudet()
                : facilitati.gasesteDupaJudet(judetCod.trim());
        return lista.stream()
                .filter(f -> tip == null || tip.isBlank() || f.getTip().equalsIgnoreCase(tip.trim()))
                .map(FacilitateDto::din)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<FacilitateDto> spitaleleMele() {
        Utilizator u = utilizatorCurent.obtine();
        List<Spital> lista = (u.getRol() == Rol.SPITAL)
                ? facilitati.gasesteSpitaleDupaResponsabil(u.getId())
                : facilitati.gasesteSpitale();
        if (lista.isEmpty() && u.getRol() == Rol.SPITAL) {
            lista = facilitati.gasesteSpitale();
        }
        return lista.stream().map(FacilitateDto::din).toList();
    }

    @Transactional
    public FacilitateDto creeaza(CreareFacilitateRequest req) {
        if (req == null || req.tip() == null || req.nume() == null || req.nume().isBlank()
                || req.adresa() == null || req.adresa().isBlank() || req.judetCod() == null
                || req.latitudine() == null || req.longitudine() == null) {
            throw new ValidationException("Tipul, numele, adresa, județul și coordonatele sunt obligatorii.");
        }
        Judet judet = judete.findByCodIgnoreCase(req.judetCod().trim())
                .orElseThrow(() -> new ResursaInexistentaException("Județ inexistent: " + req.judetCod()));
        String tipNorm = req.tip().trim().toUpperCase();
        FacilitateCritica noua = switch (tipNorm) {
            case "SPITAL" -> new Spital(req.nume().trim(), req.adresa().trim(),
                    req.latitudine(), req.longitudine(), judet,
                    req.paturiTotale() == null ? 100 : req.paturiTotale(),
                    req.paturiLibere() == null ? 20 : req.paturiLibere(),
                    req.paturiAtiTotale() == null ? 15 : req.paturiAtiTotale(),
                    req.paturiAtiLibere() == null ? 3 : req.paturiAtiLibere(),
                    req.contact(), null);
            case "PUNCT_DISTRIBUTIE" -> new PunctDistributie(req.nume().trim(), req.adresa().trim(),
                    req.latitudine(), req.longitudine(), judet,
                    req.capacitate() == null ? 500 : req.capacitate(),
                    req.program(), req.contact(), req.resurseDisponibile());
            case "CENTRU_TERMIC" -> new CentruTermic(req.nume().trim(), req.adresa().trim(),
                    req.latitudine(), req.longitudine(), judet,
                    req.capacitate() == null ? 60 : req.capacitate(),
                    req.program(), req.contact(), req.modTermic());
            case "PUNCT_INCARCARE" -> new PunctIncarcare(req.nume().trim(), req.adresa().trim(),
                    req.latitudine(), req.longitudine(), judet,
                    req.prizeDisponibile() == null ? 30 : req.prizeDisponibile(),
                    req.generatorActiv() == null || req.generatorActiv(),
                    req.program(), req.contact());
            default -> throw new ValidationException("Tip de facilitate necunoscut: " + tipNorm);
        };
        FacilitateCritica salvata = facilitati.save(noua);
        audit.inregistreaza(TipActiune.ACTUALIZARE_FACILITATE, "FacilitateCritica", salvata.getId(),
                detalii("actiune", "CREARE", "tip", salvata.getTip(), "nume", salvata.getNume()));
        return FacilitateDto.din(salvata);
    }

    @Transactional
    public FacilitateDto actualizeazaSpital(Long spitalId, ActualizareSpitalRequest req) {
        FacilitateCritica f = facilitati.findById(spitalId)
                .orElseThrow(() -> new ResursaInexistentaException("Facilitate inexistentă: " + spitalId));
        if (!(f instanceof Spital spital)) {
            throw new ValidationException("Facilitatea #" + spitalId + " nu este un spital.");
        }
        Utilizator u = utilizatorCurent.obtine();
        if (u.getRol() == Rol.SPITAL && spital.getResponsabil() != null
                && !spital.getResponsabil().getId().equals(u.getId())) {
            throw new AccessDeniedException("Poți actualiza doar spitalul asociat contului tău.");
        }
        if (req.paturiTotale() != null) spital.setPaturiTotale(req.paturiTotale());
        if (req.paturiLibere() != null) spital.setPaturiLibere(req.paturiLibere());
        if (req.paturiAtiTotale() != null) spital.setPaturiAtiTotale(req.paturiAtiTotale());
        if (req.paturiAtiLibere() != null) spital.setPaturiAtiLibere(req.paturiAtiLibere());
        if (req.stare() != null) spital.setStare(req.stare());
        if (req.program() != null && !req.program().isBlank()) spital.setProgram(req.program().trim());
        if (req.contact() != null) spital.setContact(req.contact().trim());
        spital.setActualizatLa(LocalDateTime.now());
        audit.inregistreaza(TipActiune.ACTUALIZARE_FACILITATE, "Spital", spital.getId(),
                detalii("stare", spital.getStare().name(), "paturiLibere", spital.getPaturiLibere(),
                        "paturiAtiLibere", spital.getPaturiAtiLibere()));
        return FacilitateDto.din(spital);
    }

    @Transactional
    public FacilitateDto actualizeazaStare(Long id, StareFacilitate stare, Integer ocupare) {
        FacilitateCritica f = facilitati.findById(id)
                .orElseThrow(() -> new ResursaInexistentaException("Facilitate inexistentă: " + id));
        if (stare != null) f.setStare(stare);
        if (ocupare != null) f.setOcupare(Math.min(Math.max(0, ocupare), Math.max(f.getCapacitate(), ocupare)));
        f.setActualizatLa(LocalDateTime.now());
        audit.inregistreaza(TipActiune.ACTUALIZARE_FACILITATE, "FacilitateCritica", f.getId(),
                detalii("stare", f.getStare().name(), "ocupare", f.getOcupare()));
        return FacilitateDto.din(f);
    }

    /**
     * Cerere instituțională trimisă de un spital (TipCerere.INSTITUTIONALA, confirmată oficial,
     * prioritate separată în coadă, fără date despre pacienți).
     */
    @Transactional
    public CerereCreataDto creeazaCerereInstitutionala(CerereInstitutionalaRequest req) {
        if (req == null || req.spitalId() == null || req.descriere() == null || req.descriere().trim().length() < 10
                || req.resurse() == null || req.resurse().isEmpty()) {
            throw new ValidationException("Spitalul, descrierea (min. 10 caractere) și resursele sunt obligatorii.");
        }
        FacilitateCritica f = facilitati.findById(req.spitalId())
                .orElseThrow(() -> new ResursaInexistentaException("Spital inexistent: " + req.spitalId()));
        if (!(f instanceof Spital spital)) {
            throw new ValidationException("Doar spitalele pot trimite cereri instituționale pe acest flux.");
        }
        String codUrmarire = generator.codUrmarire();
        while (cereri.existsByCodUrmarire(codUrmarire)) {
            codUrmarire = generator.codUrmarire();
        }
        String codConfirmare = generator.codConfirmare();
        CerereAjutor cerere = new CerereAjutor(
                codUrmarire, encoder.encode(codConfirmare),
                "[INSTITUȚIONAL — " + spital.getNume() + "] " + req.descriere().trim(),
                spital.getAdresa(), spital.getLatitudine(), spital.getLongitudine(),
                Math.max(10, Math.min(20, spital.getPaturiTotale() / 10)),
                true, true,
                req.nivelUrgenta() == null ? NivelUrgenta.CRITIC : req.nivelUrgenta(),
                spital.getJudet());
        cerere.setTipCerere(TipCerere.INSTITUTIONALA);
        cerere.setInstitutieNume(spital.getNume());
        cerere.setStareVerificare(StareVerificare.CONFIRMATA_OFICIAL);
        cerere.setConsimtamantGdpr(true);
        cerere.setDataConsimtamant(LocalDateTime.now());
        for (ResursaCerutaRequest r : req.resurse()) {
            Resursa res = resurse.findById(r.getResursaId())
                    .orElseThrow(() -> new ResursaInexistentaException("Resursă inexistentă: " + r.getResursaId()));
            cerere.adaugaResursaCeruta(res, Math.max(1, r.getCantitate()));
        }
        CerereAjutor salvata = cereri.save(cerere);
        sse.publica("CERERE_NOUA", spital.getJudet().getCod(), salvata.getId(),
                "Cerere instituțională " + spital.getNume() + " (" + codUrmarire + ")");
        return new CerereCreataDto(codUrmarire, codConfirmare, 30);
    }
}
