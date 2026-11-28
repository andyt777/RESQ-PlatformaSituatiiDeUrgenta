package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.config.Validari;
import ro.upb.resq.model.dto.CerereCreataDto;
import ro.upb.resq.model.dto.CerereRequest;
import ro.upb.resq.model.dto.StatusCerereDto;
import ro.upb.resq.service.CerereService;

@RestController
@Validated
@RequestMapping("/api/cereri")
@Tag(name = "Cereri de ajutor", description = "Formularul public și urmărirea după cod")
public class CerereController {

    private final CerereService cerereService;

    public CerereController(CerereService cerereService) {
        this.cerereService = cerereService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Trimite o cerere de ajutor (public)",
            description = "Întoarce codul de urmărire și codul de confirmare. Codul de confirmare apare o singură dată.")
    public CerereCreataDto trimite(@Valid @RequestBody CerereRequest cerere) {
        return cerereService.creeaza(cerere);
    }

    @GetMapping("/{cod}")
    @Operation(summary = "Statusul unei cereri după codul de urmărire (public)")
    public StatusCerereDto status(
            @PathVariable @Pattern(regexp = Validari.COD_URMARIRE, flags = Pattern.Flag.CASE_INSENSITIVE,
                    message = "codul de urmărire are forma RQ-XXXXX") String cod) {
        return cerereService.statusDupaCod(cod);
    }
}
