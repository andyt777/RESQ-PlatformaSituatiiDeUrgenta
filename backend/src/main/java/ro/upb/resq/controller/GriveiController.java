package ro.upb.resq.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.service.GriveiSfaturiService;

import java.util.List;

/**
 * Sfaturile oficiale verificate prin vocea lui Grivei (IMPLEMENTARE.md — Etapa 4):
 * cartonașe pe tip de incident, reguli de context fără AI, „Întreabă-l pe Grivei”,
 * „Rucsacul lui Grivei” și siguranța voluntarilor înainte de misiune.
 */
@RestController
@RequestMapping("/api/grivei")
public class GriveiController {

    private final GriveiSfaturiService grivei;

    public GriveiController(GriveiSfaturiService grivei) {
        this.grivei = grivei;
    }

    @GetMapping("/sfaturi")
    public List<GriveiSfaturiService.CartonasSfatDto> sfaturi(
            @RequestParam(required = false) String tip,
            @RequestParam(defaultValue = "RO") String limba) {
        return grivei.sfaturiPentruIncident(tip, limba);
    }

    @PostMapping("/context")
    public List<GriveiSfaturiService.CartonasSfatDto> sfaturiContext(@RequestBody ContextRequest req) {
        return grivei.sfaturiContextuale(req.descriere(), req.latitudine(), req.longitudine(),
                req.esteNoapte(), req.limba());
    }

    @PostMapping("/intreaba")
    public GriveiSfaturiService.RaspunsIntrebareGrivei intreaba(@Valid @RequestBody IntrebareGriveiRequest req) {
        return grivei.intreaba(req.intrebare(), req.limba());
    }

    @GetMapping("/rucsac")
    public List<GriveiSfaturiService.CartonasSfatDto> rucsac(@RequestParam(defaultValue = "RO") String limba) {
        return grivei.listaRucsac(limba);
    }

    @GetMapping("/voluntar/misiune/{id}")
    @PreAuthorize("hasAnyRole('VOLUNTAR', 'COORDONATOR', 'ADMIN')")
    public List<GriveiSfaturiService.CartonasSfatDto> sfaturiVoluntar(
            @PathVariable Long id,
            @RequestParam(defaultValue = "RO") String limba) {
        return grivei.sfaturiPentruVoluntar(id, limba);
    }

    public record ContextRequest(
            @Size(max = 2000) String descriere,
            Double latitudine,
            Double longitudine,
            Boolean esteNoapte,
            String limba
    ) {
    }

    public record IntrebareGriveiRequest(
            @NotBlank @Size(max = 500) String intrebare,
            String limba
    ) {
    }
}
