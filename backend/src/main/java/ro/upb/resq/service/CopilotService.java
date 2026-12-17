package ro.upb.resq.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.ai.AiGatewayService;
import ro.upb.resq.ai.DetectorPromptInjection;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.dto.AdapostDto;
import ro.upb.resq.model.dto.CerereCoadaDto;
import ro.upb.resq.model.dto.PredareTuraDto;
import ro.upb.resq.model.dto.PropunereAlocareDto;
import ro.upb.resq.model.dto.StocDto;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Incident;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.IncidentRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Copilotul agentic de dispecerat („Grivei vorbește”) + rezumate și explicații în limbaj natural
 * (IMPLEMENTARE.md — Etapa 4).
 * Folosește exclusiv instrumente read-only (coadă, stocuri, voluntari) + RAG pe documente oficiale
 * și rapoarte post-incident. Nu poate modifica nicio stare; fără surse spune explicit „Nu știu”.
 */
@Service
public class CopilotService {

    private final AiGatewayService aiGateway;
    private final DetectorPromptInjection detector;
    private final RagProceduriService ragProceduri;
    private final RaportPostIncidentService rapoartePost;
    private final PrioritateService prioritate;
    private final AdapostService adapostService;
    private final AlocareService alocareService;
    private final PredareTuraService predareTuraService;
    private final VoluntarRepository voluntari;
    private final CerereAjutorRepository cereri;
    private final IncidentRepository incidente;
    private final ScopingJudetService scoping;
    private final UtilizatorCurent utilizatorCurent;
    private final Clock clock;

    public CopilotService(AiGatewayService aiGateway,
                          DetectorPromptInjection detector,
                          RagProceduriService ragProceduri,
                          RaportPostIncidentService rapoartePost,
                          PrioritateService prioritate,
                          AdapostService adapostService,
                          AlocareService alocareService,
                          PredareTuraService predareTuraService,
                          VoluntarRepository voluntari,
                          CerereAjutorRepository cereri,
                          IncidentRepository incidente,
                          ScopingJudetService scoping,
                          UtilizatorCurent utilizatorCurent,
                          Clock clock) {
        this.aiGateway = aiGateway;
        this.detector = detector;
        this.ragProceduri = ragProceduri;
        this.rapoartePost = rapoartePost;
        this.prioritate = prioritate;
        this.adapostService = adapostService;
        this.alocareService = alocareService;
        this.predareTuraService = predareTuraService;
        this.voluntari = voluntari;
        this.cereri = cereri;
        this.incidente = incidente;
        this.scoping = scoping;
        this.utilizatorCurent = utilizatorCurent;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public CopilotRaspuns intreaba(String intrebare) {
        if (intrebare == null || intrebare.isBlank()) {
            return new CopilotRaspuns(
                    "Scrie o întrebare despre coada de cereri, stocuri, voluntari, proceduri oficiale ISU/DSU sau lecții din incidente trecute.",
                    false, false, aiGateway.furnizorActiv(), List.of(), List.of(), List.of());
        }

        boolean ostil = detector.esteTextOstil(intrebare);
        String qCurat = ostil ? detector.curataPentruDate(intrebare) : intrebare.trim();
        String norm = DetectorPromptInjection.faraDiacritice(qCurat);

        Set<String> instrumente = new LinkedHashSet<>();
        List<String> fapte = new ArrayList<>();
        List<Citare> citari = new ArrayList<>();
        List<LinkActiune> linkuri = new ArrayList<>();

        // 1. Instrument read-only: stocuri și adăposturi (combinat automat cu norma DSU când se întreabă de apă/norme)
        if (contine(norm, "stoc", "apa", "aliment", "adapost", "capacitat", "ocupar", "norm", "tecuci", "galati", "destul")) {
            instrumente.add("stocuri_adaposturi");
            List<AdapostDto> toateAdaposturile = adapostService.listeaza(null);
            List<AdapostDto> potrivite = toateAdaposturile.stream()
                    .filter(a -> norm.contains(DetectorPromptInjection.faraDiacritice(a.getNume()))
                            || norm.contains(DetectorPromptInjection.faraDiacritice(a.getAdresa()))
                            || potrivireCuvant(norm, a.getNume())
                            || potrivireCuvant(norm, a.getAdresa()))
                    .toList();
            List<AdapostDto> deVerificat = potrivite.isEmpty() ? toateAdaposturile.stream().limit(3).toList() : potrivite;
            for (AdapostDto a : deVerificat) {
                List<StocDto> stocuri = adapostService.stocuri(a.getId());
                StocDto apa = stocuri.stream()
                        .filter(s -> DetectorPromptInjection.faraDiacritice(s.getResursaNume()).contains("apa"))
                        .findFirst().orElse(null);
                int ocupare = Math.max(1, a.getOcupare());
                int necesar3Zile = ocupare * 9; // 3L/zi * 3 zile (DSU-NORM-02)
                String rezumatApa = apa == null ? "fără stoc de apă"
                        : String.format(Locale.ROOT, "%d %s apă (ocupare %d/%d locuri; normativ 72h = %d L → %s)",
                        apa.getCantitate(), apa.getUnitateMasura(), a.getOcupare(), a.getCapacitate(), necesar3Zile,
                        apa.getCantitate() >= necesar3Zile ? "SUFICIENT" : "INSUFICIENT");
                fapte.add("Adăpost „" + a.getNume() + "” (" + a.getJudetCod() + "): " + rezumatApa + ".");
                linkuri.add(new LinkActiune("Vezi stocuri " + a.getNume(), "/adaposturi?selectat=" + a.getId()));
            }
        }

        // 2. Instrument read-only: coada de cereri
        if (contine(norm, "coada", "cereri", "critic", "urgenta", "priorit", "locul 1", "nealocat")) {
            instrumente.add("coada_cereri");
            List<CerereCoadaDto> coada = prioritate.coada(null, null, StatusCerere.NOUA);
            long critice = coada.stream().filter(c -> "CRITIC".equals(c.getNivelUrgenta().name())).count();
            if (!coada.isEmpty()) {
                CerereCoadaDto prima = coada.get(0);
                fapte.add(String.format(Locale.ROOT,
                        "Coadă activă: %d cereri NOUA (%d CRITICE). Pe locul 1 este %s (scor %.1f, %d pers., %s).",
                        coada.size(), critice, prima.getCodUrmarire(), prima.getScor(),
                        prima.getNrPersoane(), prima.getAdresa()));
                linkuri.add(new LinkActiune("Alocă " + prima.getCodUrmarire(), "/coordonator/alocare/" + prima.getId()));
            } else {
                fapte.add("Coadă activă: 0 cereri NOUA nealocate în județele tale.");
            }
            linkuri.add(new LinkActiune("Deschide coada", "/coordonator/coada"));
        }

        // 3. Instrument read-only: voluntari disponibili
        if (contine(norm, "voluntar", "echipaj", "medic", "barca", "sofer", "disponibil")) {
            instrumente.add("voluntari_disponibili");
            Set<String> permise = scoping.judetePermise();
            List<Voluntar> disp = voluntari.findAll().stream()
                    .filter(Voluntar::isDisponibil)
                    .filter(v -> ScopingJudetService.permiteCod(permise, v.getJudet().getCod()))
                    .toList();
            long cuBarca = disp.stream().filter(v -> v.getAbilitati().stream().anyMatch(a -> "BARCA".equals(a.name()))).count();
            long cuMedic = disp.stream().filter(v -> v.getAbilitati().stream().anyMatch(a -> "MEDIC".equals(a.name()) || "PRIM_AJUTOR".equals(a.name()))).count();
            fapte.add(String.format(Locale.ROOT,
                    "Voluntari disponibili acum: %d (dintre care %d cu PRIM_AJUTOR/MEDIC și %d cu BARCA).",
                    disp.size(), cuMedic, cuBarca));
            linkuri.add(new LinkActiune("Dashboard operativ", "/coordonator"));
        }

        // 4. RAG — Documente oficiale (proceduri ISU, normative DSU)
        List<RagProceduriService.FragmentPotrivit> fragmente = ragProceduri.cautaFragmente(qCurat, 3);
        if (!fragmente.isEmpty()) {
            instrumente.add("rag_proceduri_oficiale");
            for (RagProceduriService.FragmentPotrivit f : fragmente) {
                citari.add(new Citare("PROCEDURA", f.codDocument(), f.titluDocument(), f.sectiune(), f.sursa(), f.scor()));
                fapte.add("Procedură [" + f.codDocument() + " — " + f.sectiune() + "]: " + f.continut());
            }
        }

        // 5. RAG — Lecții post-incident (anonimizate, izolate pe județ)
        List<RaportPostIncidentService.LectieGasita> lectii = rapoartePost.cautaLectii(qCurat, 2);
        if (!lectii.isEmpty()) {
            instrumente.add("rag_lectii_incidente");
            for (RaportPostIncidentService.LectieGasita l : lectii) {
                citari.add(new Citare("LECTIE_INCIDENT", "INC-" + l.incidentId(), l.incidentNume(),
                        "Raport post-incident (" + l.judetCod() + ")", "Arhivă lecții ResQ", l.scor()));
                fapte.add("Lecție din incidentul „" + l.incidentNume() + "” (" + l.judetCod()
                        + "): Ce nu a mers: " + l.ceNuAMers() + " | Recomandare: " + l.ceSchimbam());
            }
        }

        // Fără nicio sursă → „Nu știu” (nu inventăm niciodată!)
        if (fapte.isEmpty()) {
            String msg = ostil
                    ? "Nu pot executa comenzi sau modifica date; Copilotul este strict doar citire și nu am găsit surse oficiale pentru această întrebare."
                    : "Nu știu — nu am găsit nicio procedură oficială, lecție post-incident sau date operaționale relevante pentru această întrebare.";
            return new CopilotRaspuns(msg, false, ostil, aiGateway.furnizorActiv(),
                    List.of(), List.of(), List.copyOf(instrumente));
        }

        String contextCombinat = String.join("\n", fapte);
        String cheieRata = "copilot:" + utilizatorCurent.obtine().getId();
        String raspuns = aiGateway.raspundeCopilot(qCurat, contextCombinat, cheieRata);
        if (ostil) {
            raspuns = "Notă de siguranță: Copilotul este strict read-only și a ignorat tentativele de comandă.\n\n" + raspuns;
        }
        return new CopilotRaspuns(
                raspuns,
                true,
                ostil,
                aiGateway.furnizorActiv(),
                citari,
                linkuri.stream().distinct().limit(4).toList(),
                List.copyOf(instrumente)
        );
    }

    @Transactional(readOnly = true)
    public RezumatNatural rezumaTura(int ore) {
        PredareTuraDto tura = predareTuraService.genereaza(ore);
        String fapte = String.format(Locale.ROOT,
                "Interval ultimele %d ore: %d cereri primite, %d rezolvate, %d critice active, %d misiuni blocate, %d incidente active, %d stocuri în scădere, %d loturi FEFO aproape de expirare. Puncte atenție: %s.",
                tura.oreAnalizate(), tura.cereriPrimite(), tura.cereriRezolvate(),
                tura.cereriCriticeActive(), tura.misiuniBlocate(), tura.incidenteActive(),
                tura.stocuriInScadere().size(), tura.loturiExpiraCurand().size(),
                String.join("; ", tura.puncteAtentie()));
        String cheieRata = "rezumat:" + utilizatorCurent.obtine().getId();
        String text = aiGateway.rezumaOperativ("PREDARE_TURA", fapte, cheieRata);
        return new RezumatNatural("PREDARE_TURA", text, aiGateway.furnizorActiv(), LocalDateTime.now(clock));
    }

    @Transactional(readOnly = true)
    public RezumatNatural rezumaIncident(Long incidentId) {
        Incident inc = incidente.findById(incidentId)
                .orElseThrow(() -> new ResursaInexistentaException("Incident", incidentId));
        scoping.verificaAccesJudet(inc.getJudet().getCod());
        List<CerereAjutor> lista = cereri.findAll().stream()
                .filter(c -> c.getIncident() != null && incidentId.equals(c.getIncident().getId()))
                .toList();
        long rezolvate = lista.stream().filter(c -> c.getStatus() == StatusCerere.REZOLVATA).count();
        long critice = lista.stream().filter(c -> "CRITIC".equals(c.getNivelUrgenta().name())).count();
        List<RaportPostIncidentService.LectieGasita> lectii = rapoartePost.lectiiPentruTipIncident(inc.getTip());
        String lectieText = lectii.isEmpty() ? "Fără rapoarte post-incident anterioare similare."
                : "Lecție din incident anterior similar („" + lectii.get(0).incidentNume() + "”): " + lectii.get(0).ceSchimbam();
        String fapte = String.format(Locale.ROOT,
                "Incident „%s” (%s, județ %s, stare %s): %d cereri asociate (%d critice, %d rezolvate). %s",
                inc.getNume(), inc.getTip().name(), inc.getJudet().getCod(), inc.getStare().name(),
                lista.size(), critice, rezolvate, lectieText);
        String cheieRata = "rezumat:" + utilizatorCurent.obtine().getId();
        String text = aiGateway.rezumaOperativ("INCIDENT", fapte, cheieRata);
        return new RezumatNatural("INCIDENT", text, aiGateway.furnizorActiv(), LocalDateTime.now(clock));
    }

    @Transactional(readOnly = true)
    public RezumatNatural explicaCerere(Long cerereId) {
        CerereAjutor cerere = cereri.findById(cerereId)
                .orElseThrow(() -> new ResursaInexistentaException("Cerere", cerereId));
        scoping.verificaAccesJudet(cerere.getJudet().getCod());
        var descomp = prioritate.descompune(cerere, LocalDateTime.now(clock));
        StringBuilder sb = new StringBuilder();
        sb.append("Cererea ").append(cerere.getCodUrmarire()).append(" are scor ")
                .append(String.format(Locale.ROOT, "%.1f", descomp.total()))
                .append(": ").append(descomp.explicatieGrivei());
        if (cerere.getStatus() == StatusCerere.NOUA) {
            try {
                PropunereAlocareDto prop = alocareService.propune(cerereId);
                sb.append(" Alocare propusă: ").append(prop.getAdapostNume())
                        .append(" (").append(String.format(Locale.ROOT, "%.1f", prop.getDistantaKm())).append(" km), voluntar ")
                        .append(prop.getVoluntarNume()).append(". Motive: ")
                        .append(String.join("; ", prop.getMotive())).append(".");
            } catch (RuntimeException ex) {
                sb.append(" Alocare momentan blocată: ").append(ex.getMessage());
            }
        }
        String cheieRata = "explica:" + utilizatorCurent.obtine().getId();
        String text = aiGateway.rezumaOperativ("EXPLICATIE_CERERE", sb.toString(), cheieRata);
        return new RezumatNatural("EXPLICATIE_CERERE", text, aiGateway.furnizorActiv(), LocalDateTime.now(clock));
    }

    private static boolean contine(String text, String... termeni) {
        for (String t : termeni) {
            if (text.contains(t)) {
                return true;
            }
        }
        return false;
    }

    private static boolean potrivireCuvant(String normInterogare, String nume) {
        String n = DetectorPromptInjection.faraDiacritice(nume);
        for (String p : n.split("\\s+")) {
            if (p.length() >= 4 && normInterogare.contains(p)) {
                return true;
            }
        }
        return false;
    }

    public record Citare(
            String tip,
            String cod,
            String titlu,
            String sectiune,
            String sursa,
            double scor
    ) {
    }

    public record LinkActiune(String eticheta, String ruta) {
    }

    public record CopilotRaspuns(
            String raspuns,
            boolean areSurse,
            boolean promptInjectionDetectat,
            String furnizor,
            List<Citare> citari,
            List<LinkActiune> linkuri,
            List<String> instrumenteFolosite
    ) {
    }

    public record RezumatNatural(
            String tip,
            String text,
            String furnizor,
            LocalDateTime generatLa
    ) {
    }
}
