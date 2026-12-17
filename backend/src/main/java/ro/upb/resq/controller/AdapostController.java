package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.model.dto.AdapostDto;
import ro.upb.resq.model.dto.AdapostRequest;
import ro.upb.resq.model.dto.StocDto;
import ro.upb.resq.service.AdapostService;

import java.util.List;

@RestController
@PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR')")
@RequestMapping("/api/adaposturi")
@Tag(name = "Adăposturi", description = "Listare, adăugare, editare, stocuri (ADMIN, COORDONATOR)")
public class AdapostController {

    private final AdapostService adapostService;

    public AdapostController(AdapostService adapostService) {
        this.adapostService = adapostService;
    }

    @GetMapping
    @Operation(summary = "Listează adăposturile, opțional filtrate după codul județului")
    public List<AdapostDto> listeaza(@RequestParam(required = false) String judet) {
        return adapostService.listeaza(judet);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detaliile unui adăpost")
    public AdapostDto obtine(@PathVariable Long id) {
        return adapostService.obtine(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Adaugă un adăpost")
    public AdapostDto creeaza(@Valid @RequestBody AdapostRequest cerere) {
        return adapostService.creeaza(cerere);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Editează un adăpost")
    public AdapostDto editeaza(@PathVariable Long id, @Valid @RequestBody AdapostRequest cerere) {
        return adapostService.editeaza(id, cerere);
    }

    @GetMapping("/{id}/stocuri")
    @Operation(summary = "Stocurile adăpostului (cu prognoza în zile, când ML e activ)")
    public List<StocDto> stocuri(@PathVariable Long id) {
        return adapostService.stocuri(id);
    }

    @GetMapping("/{id}/qr")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'VOLUNTAR')")
    @Operation(summary = "Obține (sau generează) codul QR pentru check-in la intrarea în adăpost")
    public AdapostDto codQr(@PathVariable Long id) {
        return adapostService.obtineSauGenereazaQr(id);
    }

    public record CheckInQrRequest(String codQr, int persoane) {}

    @PostMapping("/{id}/checkin-qr")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'VOLUNTAR')")
    @Operation(summary = "Check-in/out cu QR la intrarea în adăpost (actualizează ocuparea automat)")
    public AdapostDto checkinQr(@PathVariable Long id, @RequestBody CheckInQrRequest req) {
        return adapostService.checkinQr(id, req == null ? null : req.codQr(), req == null ? 0 : req.persoane());
    }
}
