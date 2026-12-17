package ro.upb.resq.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.StareInscriere;
import ro.upb.resq.service.CheckInSigurantaService;
import ro.upb.resq.service.InscriereVoluntarService;
import ro.upb.resq.service.TuraEfortService;

import java.util.List;
import java.util.Set;

/** Endpoint-uri Etapa 5: înscriere voluntari, ture/efort și check-in siguranță („Sunt bine”). */
@RestController
@RequestMapping("/api")
public class VoluntarTerenController {

    private final InscriereVoluntarService inscrieri;
    private final TuraEfortService ture;
    private final CheckInSigurantaService checkIn;

    public VoluntarTerenController(InscriereVoluntarService inscrieri,
                                   TuraEfortService ture,
                                   CheckInSigurantaService checkIn) {
        this.inscrieri = inscrieri;
        this.ture = ture;
        this.checkIn = checkIn;
    }

    /** Formular public de înscriere ca voluntar (aprobat ulterior de coordonator/admin). */
    @PostMapping("/inscrieri-voluntari")
    @ResponseStatus(HttpStatus.CREATED)
    public InscriereVoluntarService.InscriereDto inscrieVoluntar(@Valid @RequestBody InscriereRequest req) {
        return inscrieri.trimitePublic(
                req.nume(), req.email(), req.telefon(), req.judetCod(),
                req.zona(), req.disponibilitateText(), req.motivatie(),
                req.abilitati(), req.consimtamantGdpr(), req.website());
    }

    @GetMapping("/inscrieri-voluntari")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public List<InscriereVoluntarService.InscriereDto> listeazaInscrieri(
            @RequestParam(required = false) StareInscriere stare) {
        return inscrieri.listeaza(stare);
    }

    @PutMapping("/inscrieri-voluntari/{id}/aproba")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public InscriereVoluntarService.InscriereDto aprobaInscriere(@PathVariable Long id) {
        return inscrieri.aproba(id);
    }

    @PutMapping("/inscrieri-voluntari/{id}/respinge")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public InscriereVoluntarService.InscriereDto respingeInscriere(
            @PathVariable Long id,
            @Valid @RequestBody RespingeRequest req) {
        return inscrieri.respinge(id, req.motiv());
    }

    @PostMapping("/voluntari/ture/pornire")
    @PreAuthorize("hasRole('VOLUNTAR')")
    public TuraEfortService.TuraDto pornesteTura(@RequestBody(required = false) TuraRequest req) {
        return ture.pornesteTuraMea(
                req == null ? null : req.pragOre(),
                req == null ? null : req.pragMisiuni());
    }

    @PutMapping("/voluntari/ture/inchidere")
    @PreAuthorize("hasRole('VOLUNTAR')")
    public TuraEfortService.TuraDto inchideTura() {
        return ture.inchideTuraMea();
    }

    @GetMapping("/voluntari/ture/curenta")
    @PreAuthorize("hasRole('VOLUNTAR')")
    public TuraEfortService.StareEfortDto turaCurenta() {
        return ture.stareMea();
    }

    @GetMapping("/voluntari/efort")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public List<TuraEfortService.StareEfortDto> efortVoluntari() {
        return ture.efortVoluntariAccesibili();
    }

    @PostMapping("/voluntari/checkin/verifica-locatie")
    @PreAuthorize("hasRole('VOLUNTAR')")
    public CheckInSigurantaService.RezultatVerificareZona verificaLocatie(
            @Valid @RequestBody LocatieCheckInRequest req) {
        return checkIn.verificaLocatie(req.misiuneId(), req.latitudine(), req.longitudine(), req.consimtamantLocatie());
    }

    @PostMapping("/voluntari/checkin/{id}/confirma")
    @PreAuthorize("hasRole('VOLUNTAR')")
    public CheckInSigurantaService.CheckInDto confirmaCheckIn(@PathVariable Long id) {
        return checkIn.confirmaCheckIn(id);
    }

    @GetMapping("/voluntari/checkin/active")
    @PreAuthorize("hasRole('VOLUNTAR')")
    public List<CheckInSigurantaService.CheckInDto> checkInuriActive() {
        return checkIn.activeAleMele();
    }

    public record InscriereRequest(
            @NotBlank @Size(max = 100) String nume,
            @NotBlank @Email @Size(max = 150) String email,
            @NotBlank @Pattern(regexp = "^(\\+40|0)7\\d{8}$", message = "telefon românesc invalid") String telefon,
            @NotBlank @Size(max = 5) String judetCod,
            @NotBlank @Size(max = 160) String zona,
            @NotBlank @Size(max = 200) String disponibilitateText,
            @Size(max = 1000) String motivatie,
            Set<Abilitate> abilitati,
            boolean consimtamantGdpr,
            String website
    ) {
    }

    public record RespingeRequest(@NotBlank @Size(max = 500) String motiv) {
    }

    public record TuraRequest(Integer pragOre, Integer pragMisiuni) {
    }

    public record LocatieCheckInRequest(
            @NotNull Long misiuneId,
            @NotNull Double latitudine,
            @NotNull Double longitudine,
            boolean consimtamantLocatie
    ) {
    }
}
