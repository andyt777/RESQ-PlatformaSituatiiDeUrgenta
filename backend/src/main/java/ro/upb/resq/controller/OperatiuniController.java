package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.model.dto.CautareRapidaDto;
import ro.upb.resq.model.dto.PredareTuraDto;
import ro.upb.resq.service.CautareRapidaService;
import ro.upb.resq.service.PredareTuraService;

/** Operațiuni de dispecerat: predarea turei (ultimele 8 ore) și căutare rapidă Ctrl+K (Etapa 3). */
@RestController
@RequestMapping("/api")
@Tag(name = "Dispecerat", description = "Predarea turei și căutare rapidă Ctrl+K")
public class OperatiuniController {

    private final PredareTuraService predareTura;
    private final CautareRapidaService cautareRapida;

    public OperatiuniController(PredareTuraService predareTura, CautareRapidaService cautareRapida) {
        this.predareTura = predareTura;
        this.cautareRapida = cautareRapida;
    }

    @GetMapping("/predare-tura")
    @PreAuthorize("hasRole('COORDONATOR')")
    @Operation(summary = "Rezumatul predării de tură pentru ultimele X ore (implicit 8)")
    public PredareTuraDto predareTura(@RequestParam(defaultValue = "8") int ore) {
        return predareTura.genereaza(ore);
    }

    @GetMapping("/cautare")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    @Operation(summary = "Căutare rapidă (Ctrl+K) după cod, localitate, adăpost, voluntar sau incident")
    public CautareRapidaDto cauta(@RequestParam(defaultValue = "") String q) {
        return cautareRapida.cauta(q);
    }
}
