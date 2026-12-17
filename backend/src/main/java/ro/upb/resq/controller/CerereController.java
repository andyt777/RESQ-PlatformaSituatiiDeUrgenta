package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.config.Validari;
import ro.upb.resq.model.dto.AlocareRequest;
import ro.upb.resq.model.dto.CerereCoadaDto;
import ro.upb.resq.model.dto.CerereCreataDto;
import ro.upb.resq.model.dto.CerereRequest;
import ro.upb.resq.model.dto.DuplicatRequest;
import ro.upb.resq.model.dto.GrupDuplicatDto;
import ro.upb.resq.model.dto.MisiuneDto;
import ro.upb.resq.model.dto.NivelRequest;
import ro.upb.resq.model.dto.PropunereAlocareDto;
import ro.upb.resq.model.dto.StatusCerereDto;
import ro.upb.resq.model.dto.VerificareRequest;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StareVerificare;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.service.AlocareService;
import ro.upb.resq.service.CerereService;
import ro.upb.resq.service.DuplicatService;
import ro.upb.resq.service.PrioritateService;

import java.time.LocalDate;
import java.util.List;

@RestController
@Validated
@RequestMapping("/api/cereri")
@Tag(name = "Cereri de ajutor", description = "Formularul public, urmărirea, coada, alocarea și duplicatele")
public class CerereController {

    private final CerereService cerereService;
    private final PrioritateService prioritateService;
    private final AlocareService alocareService;
    private final DuplicatService duplicatService;

    public CerereController(CerereService cerereService, PrioritateService prioritateService,
                            AlocareService alocareService, DuplicatService duplicatService) {
        this.cerereService = cerereService;
        this.prioritateService = prioritateService;
        this.alocareService = alocareService;
        this.duplicatService = duplicatService;
    }

    // ---------------------------------------------------------------- public

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Trimite o cerere de ajutor (public, cu captcha, limită de rată și Idempotency-Key)",
            description = "Întoarce codul de urmărire și codul de confirmare. Cu header-ul opțional Idempotency-Key, "
                    + "retrimiterile întorc același răspuns fără a crea o a doua cerere.")
    public CerereCreataDto trimite(
            @Valid @RequestBody CerereRequest cerere,
            @RequestHeader(value = "Idempotency-Key", required = false) String cheieIdempotenta) {
        return cheieIdempotenta == null
                ? cerereService.creeaza(cerere)
                : cerereService.creeaza(cerere, cheieIdempotenta);
    }

    @GetMapping("/{cod}")
    @Operation(summary = "Statusul unei cereri după codul de urmărire (public)")
    public StatusCerereDto status(
            @PathVariable @Pattern(regexp = Validari.COD_URMARIRE, flags = Pattern.Flag.CASE_INSENSITIVE,
                    message = "codul de urmărire are forma RQ-XXXXX") String cod) {
        return cerereService.statusDupaCod(cod);
    }

    // ---------------------------------------------------------------- coordonator

    @GetMapping("/coada")
    @PreAuthorize("hasRole('COORDONATOR')")
    @Operation(summary = "Cererile active ordonate după scor (implicit cele NOUA)")
    public List<CerereCoadaDto> coada(@RequestParam(required = false) String judet,
                                      @RequestParam(required = false) NivelUrgenta nivel,
                                      @RequestParam(required = false) StatusCerere status) {
        return prioritateService.coada(judet, nivel, status);
    }

    @GetMapping("/harta")
    @PreAuthorize("hasRole('COORDONATOR')")
    @Operation(summary = "Toate cererile (inclusiv REZOLVATA) pentru Harta incidentelor, cu filtre combinate")
    public List<CerereCoadaDto> harta(
            @RequestParam(required = false) String judet,
            @RequestParam(required = false) StatusCerere status,
            @RequestParam(required = false) NivelUrgenta nivel,
            @RequestParam(required = false) StareVerificare stareVerificare,
            @RequestParam(required = false) Long resursaId,
            @RequestParam(required = false) Long incidentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate pana) {
        return cerereService.harta(judet, status, nivel, stareVerificare, resursaId, incidentId, de, pana);
    }

    @PutMapping("/{id}/nivel")
    @PreAuthorize("hasRole('COORDONATOR')")
    @Operation(summary = "Schimbă nivelul de urgență (salvează o corectură dacă diferă de sugestia ML)")
    public CerereCoadaDto schimbaNivel(@PathVariable Long id, @Valid @RequestBody NivelRequest cerere) {
        return cerereService.schimbaNivel(id, cerere.getNivelUrgenta());
    }

    @PutMapping("/{id}/verificare")
    @PreAuthorize("hasRole('COORDONATOR')")
    @Operation(summary = "Actualizează starea de verificare a unei cereri fără a-i scădea scorul")
    public CerereCoadaDto actualizeazaVerificare(@PathVariable Long id, @Valid @RequestBody VerificareRequest request) {
        return cerereService.actualizeazaVerificare(id, request.stareVerificare());
    }

    @PostMapping("/{id}/alocare")
    @PreAuthorize("hasRole('COORDONATOR')")
    @Operation(summary = "Propune alocarea: cel mai apropiat adăpost cu stoc și un voluntar potrivit (nu salvează)")
    public PropunereAlocareDto propune(@PathVariable Long id) {
        return alocareService.propune(id);
    }

    @PutMapping("/{id}/alocare")
    @PreAuthorize("hasRole('COORDONATOR')")
    @Operation(summary = "Confirmă alocarea propusă sau una modificată de coordonator (Plan B, prag efort, fără contact)")
    public MisiuneDto confirma(@PathVariable Long id, @Valid @RequestBody AlocareRequest cerere) {
        return alocareService.confirma(
                id,
                cerere.getAdapostId(),
                cerere.getVoluntarId(),
                cerere.getAdapostSecundarId(),
                cerere.isForteazaPestePrag(),
                cerere.getMotivFortare(),
                cerere.getLivrareFaraContact());
    }

    @GetMapping("/duplicate")
    @PreAuthorize("hasRole('COORDONATOR')")
    @Operation(summary = "Grupurile de posibile duplicate încă nerezolvate")
    public List<GrupDuplicatDto> duplicate() {
        return duplicatService.nerezolvate();
    }

    @PutMapping("/duplicate/{grupId}")
    @PreAuthorize("hasRole('COORDONATOR')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Unește grupul (cererea reprezentativă rămâne) sau respinge gruparea")
    public void rezolvaDuplicate(@PathVariable Long grupId, @RequestBody DuplicatRequest decizie) {
        duplicatService.rezolva(grupId, decizie);
    }
}
