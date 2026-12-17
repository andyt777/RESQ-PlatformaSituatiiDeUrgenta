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
import ro.upb.resq.model.dto.NotitaDto;
import ro.upb.resq.model.dto.NotitaRequest;
import ro.upb.resq.service.NotitaService;

import java.util.List;

/** Notițe de comunicare între coordonator și voluntar pe cerere sau misiune (Etapa 3). */
@RestController
@RequestMapping("/api")
@Tag(name = "Notițe", description = "Mesaje operaționale coordonator ↔ voluntar pe cerere și misiune")
public class NotitaController {

    private final NotitaService notite;

    public NotitaController(NotitaService notite) {
        this.notite = notite;
    }

    @GetMapping("/cereri/{cerereId}/notite")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    @Operation(summary = "Listează notițele atașate unei cereri")
    public List<NotitaDto> pentruCerere(@PathVariable Long cerereId) {
        return notite.pentruCerere(cerereId);
    }

    @PostMapping("/cereri/{cerereId}/notite")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Adaugă o notiță pe cerere (vizibilă și voluntarului alocat)")
    public NotitaDto adaugaLaCerere(@PathVariable Long cerereId, @Valid @RequestBody NotitaRequest req) {
        return notite.adaugaLaCerere(cerereId, req.mesaj());
    }

    @GetMapping("/misiuni/{misiuneId}/notite")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'VOLUNTAR', 'ADMIN')")
    @Operation(summary = "Listează notițele unei misiuni (coordonator sau voluntarul alocat)")
    public List<NotitaDto> pentruMisiune(@PathVariable Long misiuneId) {
        return notite.pentruMisiune(misiuneId);
    }

    @PostMapping("/misiuni/{misiuneId}/notite")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'VOLUNTAR', 'ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Adaugă o notiță pe misiune")
    public NotitaDto adaugaLaMisiune(@PathVariable Long misiuneId, @Valid @RequestBody NotitaRequest req) {
        return notite.adaugaLaMisiune(misiuneId, req.mesaj());
    }
}
