package ro.upb.resq.service;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.model.dto.CautareRapidaDto;
import ro.upb.resq.model.dto.CautareRapidaDto.RezultatCautare;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Incident;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.CerereSpecificatii;
import ro.upb.resq.repository.IncidentRepository;
import ro.upb.resq.repository.VoluntarRepository;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Căutare rapidă globală (Ctrl+K) după cod de cerere, localitate/adresă, adăpost, voluntar sau incident,
 * izolată strict pe județele atribuite coordonatorului (IMPLEMENTARE.md — Etapa 3).
 */
@Service
public class CautareRapidaService {

    private static final int MAX_PE_CATEGORIE = 5;

    private final CerereAjutorRepository cereri;
    private final AdapostRepository adaposturi;
    private final VoluntarRepository voluntari;
    private final IncidentRepository incidente;
    private final ScopingJudetService scoping;

    public CautareRapidaService(CerereAjutorRepository cereri, AdapostRepository adaposturi,
                                VoluntarRepository voluntari, IncidentRepository incidente,
                                ScopingJudetService scoping) {
        this.cereri = cereri;
        this.adaposturi = adaposturi;
        this.voluntari = voluntari;
        this.incidente = incidente;
        this.scoping = scoping;
    }

    @Transactional(readOnly = true)
    public CautareRapidaDto cauta(String interogare) {
        String text = interogare == null ? "" : interogare.trim();
        if (text.length() < 2) {
            return new CautareRapidaDto(text, List.of());
        }
        String q = normalizeaza(text);
        Set<String> permise = scoping.judetePermise();
        if (permise != null && permise.isEmpty()) {
            return new CautareRapidaDto(text, List.of());
        }

        List<RezultatCautare> rezultate = new ArrayList<>();

        // 1. Cereri (cod, adresă/localitate, descriere)
        List<CerereAjutor> listaCereri = cereri.findAll(
                Specification.<CerereAjutor>unrestricted().and(CerereSpecificatii.dinJudete(permise)));
        listaCereri.stream()
                .filter(c -> contine(c.getCodUrmarire(), q)
                        || contine(c.getAdresa(), q)
                        || contine(c.getDescriere(), q)
                        || contine(c.getJudet().getCod(), q))
                .limit(MAX_PE_CATEGORIE)
                .forEach(c -> rezultate.add(new RezultatCautare(
                        "CERERE",
                        c.getId(),
                        c.getCodUrmarire() + " · " + c.getNivelUrgenta() + " (" + c.getStatus() + ")",
                        c.getAdresa() + " — " + scurteaza(c.getDescriere(), 70),
                        c.getStatus().esteActiva() ? "/coordonator/alocare/" + c.getId() : "/coordonator/harta")));

        // 2. Adăposturi
        List<Adapost> listaAdaposturi = adaposturi.findToateCuJudet();
        listaAdaposturi.stream()
                .filter(a -> ScopingJudetService.permiteCod(permise, a.getJudet().getCod()))
                .filter(a -> contine(a.getNume(), q) || contine(a.getAdresa(), q) || contine(a.getJudet().getNume(), q))
                .limit(MAX_PE_CATEGORIE)
                .forEach(a -> rezultate.add(new RezultatCautare(
                        "ADAPOST",
                        a.getId(),
                        a.getNume() + " (" + a.getJudet().getCod() + ")",
                        a.getAdresa() + " · Ocupare " + a.getOcupare() + "/" + a.getCapacitate(),
                        "/stocuri/" + a.getId())));

        // 3. Voluntari
        List<Voluntar> listaVoluntari = voluntari.findFiltrati(null, null);
        listaVoluntari.stream()
                .filter(v -> ScopingJudetService.permiteCod(permise, v.getJudet().getCod()))
                .filter(v -> contine(v.getUtilizator().getNume(), q)
                        || contine(v.getTelefon(), q)
                        || contine(v.getJudet().getNume(), q))
                .limit(MAX_PE_CATEGORIE)
                .forEach(v -> rezultate.add(new RezultatCautare(
                        "VOLUNTAR",
                        v.getId(),
                        v.getUtilizator().getNume() + " (" + v.getJudet().getCod() + ")",
                        v.getTelefon() + " · " + (v.isDisponibil() ? "Disponibil" : "Ocupat"),
                        "/coordonator/coada")));

        // 4. Incidente
        List<Incident> listaIncidente = permise == null
                ? incidente.findAllByOrderByInceputDesc()
                : incidente.findByJudetCodInOrderByInceputDesc(permise);
        listaIncidente.stream()
                .filter(i -> contine(i.getNume(), q) || contine(i.getJudet().getNume(), q))
                .limit(MAX_PE_CATEGORIE)
                .forEach(i -> rezultate.add(new RezultatCautare(
                        "INCIDENT",
                        i.getId(),
                        i.getNume() + " (" + i.getJudet().getCod() + ")",
                        i.getTip() + " · " + i.getStare(),
                        "/coordonator/harta")));

        return new CautareRapidaDto(text, rezultate);
    }

    private static boolean contine(String sursa, String q) {
        return sursa != null && normalizeaza(sursa).contains(q);
    }

    private static String normalizeaza(String text) {
        String n = Normalizer.normalize(text, Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static String scurteaza(String text, int max) {
        if (text == null || text.length() <= max) {
            return text == null ? "" : text;
        }
        return text.substring(0, max - 1) + "…";
    }
}
