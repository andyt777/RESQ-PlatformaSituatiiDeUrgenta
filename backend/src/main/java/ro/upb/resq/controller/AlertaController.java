package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.model.dto.AlertaDto;
import ro.upb.resq.service.AlertaService;

import java.util.List;

@RestController
@PreAuthorize("hasRole('COORDONATOR')")
@RequestMapping("/api/alerte")
@Tag(name = "Alerte", description = "Stocuri sub prag, prognoze de epuizare, misiuni blocate (COORDONATOR)")
public class AlertaController {

    private final AlertaService alertaService;

    public AlertaController(AlertaService alertaService) {
        this.alertaService = alertaService;
    }

    @GetMapping
    @Operation(summary = "Alertele necitite, cele mai noi primele")
    public List<AlertaDto> necitite() {
        return alertaService.necitite();
    }

    @PutMapping("/{id}/citita")
    @Operation(summary = "Marchează alerta ca citită")
    public AlertaDto marcheazaCitita(@PathVariable Long id) {
        return alertaService.marcheazaCitita(id);
    }
}
