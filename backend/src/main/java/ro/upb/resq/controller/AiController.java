package ro.upb.resq.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.ai.AiGatewayService;
import ro.upb.resq.ai.AsistentLlm;
import ro.upb.resq.model.dto.ResursaDto;
import ro.upb.resq.model.enums.CategorieDocument;
import ro.upb.resq.model.enums.TipIncident;
import ro.upb.resq.service.CopilotService;
import ro.upb.resq.service.NomenclatorService;
import ro.upb.resq.service.RagProceduriService;
import ro.upb.resq.service.RaportPostIncidentService;

import java.util.List;

/**
 * Endpoint-uri AI & RAG (IMPLEMENTARE.md — Etapa 4):
 * completare structurată din text/voce, Copilot de dispecerat (read-only),
 * rezumate/explicații, documente oficiale RAG (încărcare doar ADMIN) și rapoarte post-incident.
 */
@RestController
@RequestMapping("/api")
public class AiController {

    private final AiGatewayService aiGateway;
    private final CopilotService copilot;
    private final RagProceduriService ragProceduri;
    private final RaportPostIncidentService rapoartePost;
    private final NomenclatorService nomenclator;

    public AiController(AiGatewayService aiGateway,
                        CopilotService copilot,
                        RagProceduriService ragProceduri,
                        RaportPostIncidentService rapoartePost,
                        NomenclatorService nomenclator) {
        this.aiGateway = aiGateway;
        this.copilot = copilot;
        this.ragProceduri = ragProceduri;
        this.rapoartePost = rapoartePost;
        this.nomenclator = nomenclator;
    }

    /** Public (cu anonimizare și limită de rată): extrage câmpuri propuse pentru formularul cetățeanului. */
    @PostMapping("/ai/extrage-cerere")
    public AsistentLlm.RezultatExtragereCerere extrageCerere(@Valid @RequestBody TextRequest req,
                                                             HttpServletRequest http) {
        List<String> resurseDisponibile = nomenclator.resurse().stream()
                .map(ResursaDto::getNume)
                .toList();
        String cheie = "public:" + (http.getRemoteAddr() == null ? "anon" : http.getRemoteAddr());
        return aiGateway.extrageCerereDinText(req.text(), resurseDisponibile, cheie);
    }

    @GetMapping("/ai/status")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public StatusAiDto statusAi() {
        return new StatusAiDto(
                aiGateway.esteLlmExternActiv(),
                aiGateway.furnizorActiv(),
                aiGateway.modelActiv(),
                aiGateway.apeluriAzi(),
                aiGateway.bugetZilnic()
        );
    }

    @PostMapping("/ai/copilot")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public CopilotService.CopilotRaspuns copilot(@Valid @RequestBody IntrebareRequest req) {
        return copilot.intreaba(req.intrebare());
    }

    @GetMapping("/ai/rezumat-tura")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public CopilotService.RezumatNatural rezumatTura(@RequestParam(defaultValue = "8") int ore) {
        return copilot.rezumaTura(ore);
    }

    @GetMapping("/ai/rezumat-incident/{id}")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public CopilotService.RezumatNatural rezumatIncident(@PathVariable Long id) {
        return copilot.rezumaIncident(id);
    }

    @GetMapping("/ai/explica-cerere/{id}")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public CopilotService.RezumatNatural explicaCerere(@PathVariable Long id) {
        return copilot.explicaCerere(id);
    }

    // ---- RAG Proceduri oficiale ----

    @GetMapping("/rag/documente")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public List<RagProceduriService.DocumentSumar> documente() {
        return ragProceduri.listeazaToate();
    }

    @GetMapping("/rag/cauta")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public List<RagProceduriService.FragmentPotrivit> cautaProceduri(@RequestParam String q) {
        return ragProceduri.cautaFragmente(q, 5);
    }

    @GetMapping("/rag/evaluare")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public RagProceduriService.RezultatEvaluareRag evalueazaRag() {
        return ragProceduri.evalueazaCalitateRag();
    }

    @PostMapping("/rag/documente")
    @PreAuthorize("hasRole('ADMIN')")
    public RagProceduriService.DocumentSumar incarcaDocument(@Valid @RequestBody DocumentRequest req) {
        return ragProceduri.incarcaDocument(
                req.codDocument(), req.titlu(), req.sursa(), req.categorie(), req.versiune(), req.continut());
    }

    @DeleteMapping("/rag/documente/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public void dezactiveazaDocument(@PathVariable Long id) {
        ragProceduri.dezactiveazaDocument(id);
    }

    // ---- Rapoarte post-incident & lecții ----

    @GetMapping("/rapoarte-post-incident")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public List<RaportPostIncidentService.RaportDto> rapoartePostIncident() {
        return rapoartePost.listeazaAccesibile();
    }

    @PostMapping("/rapoarte-post-incident/{incidentId}")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public RaportPostIncidentService.RaportDto salveazaRaportPostIncident(
            @PathVariable Long incidentId,
            @Valid @RequestBody RaportPostIncidentRequest req) {
        return rapoartePost.salveaza(incidentId, req.ceAMers(), req.ceNuAMers(), req.ceSchimbam());
    }

    @GetMapping("/rapoarte-post-incident/lectii")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public List<RaportPostIncidentService.LectieGasita> lectiiPentruTip(@RequestParam TipIncident tip) {
        return rapoartePost.lectiiPentruTipIncident(tip);
    }

    public record TextRequest(@NotBlank @Size(max = 2000) String text) {
    }

    public record IntrebareRequest(@NotBlank @Size(max = 1000) String intrebare) {
    }

    public record DocumentRequest(
            @NotBlank @Size(max = 60) String codDocument,
            @NotBlank @Size(max = 200) String titlu,
            @NotBlank @Size(max = 160) String sursa,
            @NotNull CategorieDocument categorie,
            @Size(max = 30) String versiune,
            @NotBlank @Size(max = 15000) String continut
    ) {
    }

    public record RaportPostIncidentRequest(
            @NotBlank @Size(max = 2000) String ceAMers,
            @NotBlank @Size(max = 2000) String ceNuAMers,
            @NotBlank @Size(max = 2000) String ceSchimbam
    ) {
    }

    public record StatusAiDto(
            boolean llmExternActiv,
            String furnizor,
            String model,
            long apeluriAzi,
            int bugetZilnic
    ) {
    }
}
