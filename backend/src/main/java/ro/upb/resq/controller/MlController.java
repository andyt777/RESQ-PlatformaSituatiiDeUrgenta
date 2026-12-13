package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.ml.MlHealthDto;
import ro.upb.resq.ml.ReantrenareRezultatDto;
import ro.upb.resq.model.dto.CorecturaUrgentaDto;
import ro.upb.resq.service.MlService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ml")
@Tag(name = "Machine Learning", description = "Metricile modelelor, corecturile coordonatorilor și reantrenarea")
public class MlController {

    private final MlService mlService;

    public MlController(MlService mlService) {
        this.mlService = mlService;
    }

    @GetMapping("/health")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR')")
    @Operation(summary = "Verifică dacă serviciul ML este activ")
    public MlHealthDto health() {
        return mlService.health();
    }

    @GetMapping("/metrici")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR')")
    @Operation(summary = "Performanța modelelor ML și comparația cu variantele de bază")
    public Map<String, Object> metrici() {
        return mlService.metrici();
    }

    @GetMapping("/corecturi")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Corecturile de urgență înregistrate de coordonatori (cele mai recente 500)")
    public List<CorecturaUrgentaDto> corecturi(@RequestParam(defaultValue = "true") boolean nefolosite) {
        return mlService.corecturi(nefolosite);
    }

    @PostMapping("/reantrenare/urgenta")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Pornește reantrenarea modelului de clasificare a urgenței cu corecturile nefolosite")
    public ReantrenareRezultatDto reantreneazaUrgenta() {
        return mlService.reantreneazaUrgenta();
    }
}
