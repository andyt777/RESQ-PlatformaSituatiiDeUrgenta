package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.model.dto.DisponibilitateRequest;
import ro.upb.resq.model.dto.FinalizareManualaRequest;
import ro.upb.resq.model.dto.FinalizareRequest;
import ro.upb.resq.model.dto.MisiuneDto;
import ro.upb.resq.model.dto.RezultatActiuneOfflineDto;
import ro.upb.resq.model.dto.SincronizareRequest;
import ro.upb.resq.model.dto.UtilizatorDto;
import ro.upb.resq.security.RateLimiter;
import ro.upb.resq.security.UtilizatorCurent;
import ro.upb.resq.service.MisiuneService;
import ro.upb.resq.service.SincronizareService;
import ro.upb.resq.service.VoluntarService;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Misiuni", description = "Misiunile voluntarului și intervențiile coordonatorului")
public class MisiuneController {

    private final MisiuneService misiuneService;
    private final VoluntarService voluntarService;
    private final SincronizareService sincronizareService;
    private final RateLimiter rateLimiter;
    private final UtilizatorCurent utilizatorCurent;

    public MisiuneController(MisiuneService misiuneService, VoluntarService voluntarService,
                             SincronizareService sincronizareService, RateLimiter rateLimiter,
                             UtilizatorCurent utilizatorCurent) {
        this.misiuneService = misiuneService;
        this.voluntarService = voluntarService;
        this.sincronizareService = sincronizareService;
        this.rateLimiter = rateLimiter;
        this.utilizatorCurent = utilizatorCurent;
    }

    // ---------------------------------------------------------------- voluntar

    @GetMapping("/voluntari/profil")
    @PreAuthorize("hasRole('VOLUNTAR')")
    @Operation(summary = "Profilul și disponibilitatea voluntarului logat")
    public UtilizatorDto profil() {
        return voluntarService.profilCurent();
    }

    @GetMapping("/voluntari/misiuni")
    @PreAuthorize("hasRole('VOLUNTAR')")
    @Operation(summary = "Misiunile voluntarului logat")
    public List<MisiuneDto> aleMele() {
        return misiuneService.aleMele();
    }

    @PutMapping("/voluntari/disponibilitate")
    @PreAuthorize("hasRole('VOLUNTAR')")
    @Operation(summary = "Voluntarul își schimbă disponibilitatea")
    public UtilizatorDto disponibilitate(@Valid @RequestBody DisponibilitateRequest cerere) {
        return voluntarService.schimbaDisponibilitatea(cerere.getDisponibil());
    }

    @PostMapping("/voluntari/sincronizare")
    @PreAuthorize("hasRole('VOLUNTAR')")
    @Operation(summary = "Sincronizează în ordine acțiunile făcute offline de voluntar")
    public List<RezultatActiuneOfflineDto> sincronizeaza(@Valid @RequestBody SincronizareRequest cerere) {
        rateLimiter.verificaUtilizator("sincronizare", utilizatorCurent.id(), RateLimiter.LIMITA_SINCRONIZARE);
        return sincronizareService.sincronizeaza(cerere.getActiuni());
    }

    @PutMapping("/misiuni/{id}/pornire")
    @PreAuthorize("hasRole('VOLUNTAR')")
    @Operation(summary = "Misiunea trece în livrare")
    public MisiuneDto porneste(@PathVariable Long id) {
        return misiuneService.porneste(id);
    }

    @PutMapping("/misiuni/{id}/finalizare")
    @PreAuthorize("hasRole('VOLUNTAR')")
    @Operation(summary = "Închide misiunea cu codul de confirmare dat de persoana ajutată")
    public MisiuneDto finalizeaza(@PathVariable Long id, @Valid @RequestBody FinalizareRequest cerere) {
        return misiuneService.finalizeaza(id, cerere.getCodConfirmare());
    }

    // ---------------------------------------------------------------- coordonator

    @GetMapping("/voluntari")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    @Operation(summary = "Lista voluntarilor (filtrabilă după județ și disponibilitate)")
    public List<UtilizatorDto> voluntari(@RequestParam(required = false) String judet,
                                         @RequestParam(required = false) Boolean disponibil) {
        return voluntarService.lista(judet, disponibil);
    }

    @PutMapping("/misiuni/{id}/deblocare")
    @PreAuthorize("hasRole('COORDONATOR')")
    @Operation(summary = "Deblochează o misiune blocată după 5 coduri greșite")
    public MisiuneDto deblocheaza(@PathVariable Long id) {
        return misiuneService.deblocheaza(id);
    }

    @PutMapping("/misiuni/{id}/finalizare-manuala")
    @PreAuthorize("hasRole('COORDONATOR')")
    @Operation(summary = "Finalizează fără cod, cu motiv (trece în jurnalul de audit)")
    public MisiuneDto finalizeazaManual(@PathVariable Long id, @Valid @RequestBody FinalizareManualaRequest cerere) {
        return misiuneService.finalizeazaManual(id, cerere.getMotiv());
    }
}
