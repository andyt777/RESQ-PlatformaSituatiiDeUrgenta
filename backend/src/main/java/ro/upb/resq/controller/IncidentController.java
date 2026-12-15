package ro.upb.resq.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.config.ConfigurareIncident;
import ro.upb.resq.model.dto.IncidentDto;
import ro.upb.resq.model.dto.IncidentRequest;
import ro.upb.resq.model.dto.ZonaHartaDto;
import ro.upb.resq.model.dto.ZonaHartaRequest;
import ro.upb.resq.model.dto.ZonaTacutaDto;
import ro.upb.resq.model.enums.StareIncident;
import ro.upb.resq.service.IncidentService;

import java.util.List;

/**
 * Endpointuri pentru incidente majore, straturi/zone de hartă și detecția „Zonelor tăcute”
 * (IMPLEMENTARE.md — Etapa 2).
 */
@RestController
@RequestMapping("/api/incidente")
@PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
public class IncidentController {

    private final IncidentService incidente;

    public IncidentController(IncidentService incidente) {
        this.incidente = incidente;
    }

    @GetMapping("/configurari")
    public List<ConfigurareIncident> configurari() {
        return incidente.configurariDisponibile();
    }

    @GetMapping
    public List<IncidentDto> listeaza(@RequestParam(required = false) StareIncident stare,
                                      @RequestParam(required = false) String judet) {
        return incidente.listeaza(stare, judet);
    }

    @GetMapping("/{id}")
    public IncidentDto obtine(@PathVariable Long id) {
        return incidente.obtine(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentDto creeaza(@Valid @RequestBody IncidentRequest request) {
        return incidente.creeaza(request);
    }

    @PutMapping("/{id}/inchidere")
    public IncidentDto inchide(@PathVariable Long id) {
        return incidente.inchide(id);
    }

    @PutMapping("/{id}/cereri/{cerereId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ataseazaCerere(@PathVariable Long id, @PathVariable Long cerereId) {
        incidente.ataseazaCerere(id, cerereId);
    }

    @DeleteMapping("/{id}/cereri/{cerereId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void detaseazaCerere(@PathVariable Long id, @PathVariable Long cerereId) {
        incidente.detaseazaCerere(id, cerereId);
    }

    @GetMapping("/{id}/zone")
    public List<ZonaHartaDto> listeazaZone(@PathVariable Long id) {
        return incidente.listeazaZone(id);
    }

    @PostMapping("/{id}/zone")
    @ResponseStatus(HttpStatus.CREATED)
    public ZonaHartaDto adaugaZona(@PathVariable Long id, @Valid @RequestBody ZonaHartaRequest request) {
        return incidente.adaugaZona(id, request);
    }

    @DeleteMapping("/zone/{zonaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void stergeZona(@PathVariable Long zonaId) {
        incidente.stergeZona(zonaId);
    }

    @GetMapping("/{id}/zone-tacute")
    public List<ZonaTacutaDto> zoneTacute(@PathVariable Long id,
                                          @RequestParam(required = false) Integer ore) {
        return incidente.zoneTacute(id, ore);
    }
}
