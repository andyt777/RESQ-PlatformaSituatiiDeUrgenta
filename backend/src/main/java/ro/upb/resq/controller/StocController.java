package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.model.dto.MiscareStocDto;
import ro.upb.resq.model.dto.MiscareStocRequest;
import ro.upb.resq.service.StocService;

import java.util.List;

@RestController
@PreAuthorize("hasRole('COORDONATOR')")
@RequestMapping("/api/stocuri")
@Tag(name = "Stocuri", description = "Donații, distribuiri și istoricul mișcărilor (COORDONATOR)")
public class StocController {

    private final StocService stocService;

    public StocController(StocService stocService) {
        this.stocService = stocService;
    }

    @PostMapping("/{id}/miscari")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Înregistrează o intrare (donație) sau o ieșire (distribuire)")
    public MiscareStocDto inregistreaza(@PathVariable Long id, @Valid @RequestBody MiscareStocRequest cerere) {
        return stocService.inregistreazaMiscare(id, cerere);
    }

    @GetMapping("/{id}/miscari")
    @Operation(summary = "Istoricul mișcărilor unui stoc, cele mai noi primele")
    public List<MiscareStocDto> istoric(@PathVariable Long id) {
        return stocService.istoric(id);
    }
}
